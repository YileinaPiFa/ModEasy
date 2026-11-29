package com.ylnpf.ezmodopt.boot;

import com.ylnpf.ezmodopt.EzModOptConfig;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.data.IMetadataSection;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class DiskAtlasCache {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-AtlasCache");
    private static final int MAGIC = 0x455A4154;
    private static final int FORMAT_VERSION = 1;
    private static final int FLAG_HAS_MCMETA = 1;
    private static final int MAX_CACHEABLE_PIXELS = 512 * 512;
    private static final int FULL_HASH_THRESHOLD = 32768;
    private static final int SAMPLE_CHUNK_BYTES = 4096;

    private static volatile File cacheDir;
    private static volatile String activeFingerprint;
    private static volatile boolean readyForRead = false;
    private static volatile FileChannel readChannel;
    private static volatile MappedByteBuffer mappedData;

    private static final ConcurrentHashMap<String, CacheIndexEntry> readIndex = new ConcurrentHashMap<>(32768);
    private static final ConcurrentHashMap<String, PendingEntry> pendingWrites = new ConcurrentHashMap<>(16384);
    private static final AtomicBoolean flushScheduled = new AtomicBoolean(false);
    private static final AtomicBoolean dirtyIndexNeedsRewrite = new AtomicBoolean(false);
    private static volatile boolean clearRequested = false;

    private DiskAtlasCache() {}

    public static final class CacheIndexEntry {
        public final long offset;
        public final int width;
        public final int height;
        public final int flags;

        CacheIndexEntry(long offset, int width, int height, int flags) {
            this.offset = offset;
            this.width = width;
            this.height = height;
            this.flags = flags;
        }

        public boolean hasMcmeta() {
            return (flags & FLAG_HAS_MCMETA) != 0;
        }
    }

    public static final class CachedHit {
        public final BufferedImage image;
        public final boolean hasMcmeta;

        CachedHit(BufferedImage image, boolean hasMcmeta) {
            this.image = image;
            this.hasMcmeta = hasMcmeta;
        }
    }

    private static final class PendingEntry {
        final int width;
        final int height;
        final int flags;
        final int[] pixels;

        PendingEntry(int width, int height, int flags, int[] pixels) {
            this.width = width;
            this.height = height;
            this.flags = flags;
            this.pixels = pixels;
        }
    }

    public static final class StaticCachedResource implements IResource {
        private static final byte[] EMPTY = new byte[0];

        @Override
        public InputStream func_110527_b() {
            return new ByteArrayInputStream(EMPTY);
        }

        @Override
        public boolean func_110528_c() {
            return false;
        }

        @Override
        public IMetadataSection func_110526_a(String sectionName) {
            return null;
        }
    }

    public static synchronized void prepare(File gameDir) {
        if (!EzModOptConfig.enableDiskAtlasCache || gameDir == null) {
            return;
        }
        try {
            cacheDir = new File(new File(gameDir, ".cache"), "ezmodopt");
            if (!cacheDir.exists() && !cacheDir.mkdirs()) {
                LOGGER.warn("Unable to create atlas cache directory: {}", cacheDir);
                return;
            }

            File clearMarker = new File(cacheDir, ".clear_on_boot");
            if (clearMarker.exists()) {
                clearMarker.delete();
                deleteCacheFiles();
                LOGGER.info("Cleared disk atlas cache as requested.");
            }

            activeFingerprint = computeFingerprint(gameDir);
            loadExistingIndex();
        } catch (Throwable t) {
            LOGGER.warn("DiskAtlasCache initialization failed, falling back to normal loading", t);
            readyForRead = false;
        }
    }

    public static void requestClearOnNextBoot() {
        clearRequested = true;
        if (cacheDir != null) {
            try {
                File marker = new File(cacheDir, ".clear_on_boot");
                if (!marker.exists()) {
                    marker.createNewFile();
                }
            } catch (IOException ignored) {
            }
        }
    }

    public static boolean isReadyForRead() {
        return readyForRead && EzModOptConfig.enableDiskAtlasCache && !clearRequested;
    }

    public static CachedHit get(String key) {
        if (!isReadyForRead() || key == null) {
            return null;
        }
        CacheIndexEntry entry = readIndex.get(key);
        FileChannel ch = readChannel;
        if (entry == null || ch == null || !ch.isOpen()) {
            return null;
        }
        int pixelCount = entry.width * entry.height;
        if (entry.width <= 0 || entry.height <= 0 || pixelCount <= 0 || pixelCount > MAX_CACHEABLE_PIXELS || entry.offset < 0L) {
            invalidateCorruptEntry(key);
            return null;
        }
        try {
            int byteLen = pixelCount * 4;
            BufferedImage img = new BufferedImage(entry.width, entry.height, BufferedImage.TYPE_INT_ARGB);
            int[] dst = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();

            MappedByteBuffer mmap = mappedData;
            if (mmap != null && entry.offset + byteLen <= mmap.capacity()) {
                ByteBuffer slice = mmap.duplicate();
                slice.position((int) entry.offset);
                slice.limit((int) (entry.offset + byteLen));
                slice.order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(dst);
                BootProfiler.recordAtlasHit();
                return new CachedHit(img, entry.hasMcmeta());
            }

            ByteBuffer buf = ByteBuffer.allocate(byteLen).order(ByteOrder.LITTLE_ENDIAN);
            long pos = entry.offset;
            while (buf.hasRemaining()) {
                int r = ch.read(buf, pos);
                if (r < 0) {
                    invalidateCorruptEntry(key);
                    return null;
                }
                pos += r;
            }
            buf.flip();
            buf.asIntBuffer().get(dst);
            BootProfiler.recordAtlasHit();
            return new CachedHit(img, entry.hasMcmeta());
        } catch (Throwable t) {
            invalidateCorruptEntry(key);
            return null;
        }
    }

    private static void invalidateCorruptEntry(String key) {
        readIndex.remove(key);
        dirtyIndexNeedsRewrite.set(true);
    }

    public static void recordForWrite(String key, BufferedImage image, boolean hasMcmeta) {
        if (!EzModOptConfig.enableDiskAtlasCache || clearRequested || cacheDir == null || key == null || image == null) {
            return;
        }
        BootProfiler.recordAtlasMiss();
        if (readIndex.containsKey(key)) {
            return;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        if (w <= 0 || h <= 0 || (long) w * h > MAX_CACHEABLE_PIXELS) {
            return;
        }
        try {
            int[] pixels;
            if (image.getType() == BufferedImage.TYPE_INT_ARGB && image.getRaster().getDataBuffer() instanceof DataBufferInt) {
                int[] raw = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
                pixels = Arrays.copyOf(raw, raw.length);
            } else {
                pixels = new int[w * h];
                image.getRGB(0, 0, w, h, pixels, 0, w);
            }
            int flags = hasMcmeta ? FLAG_HAS_MCMETA : 0;
            pendingWrites.put(key, new PendingEntry(w, h, flags, pixels));
        } catch (Throwable ignored) {
        }
    }

    public static void scheduleAsyncFlush() {
        if (!EzModOptConfig.enableDiskAtlasCache || clearRequested || cacheDir == null) {
            return;
        }
        if (pendingWrites.isEmpty() && !dirtyIndexNeedsRewrite.get()) {
            return;
        }
        if (!flushScheduled.compareAndSet(false, true)) {
            return;
        }
        Thread writer = new Thread(() -> {
            try {
                Thread.sleep(2500L);
                flushToDisk();
            } catch (Throwable t) {
                LOGGER.warn("Async atlas cache flush failed", t);
            } finally {
                flushScheduled.set(false);
                if (!pendingWrites.isEmpty() && !clearRequested) {
                    scheduleAsyncFlush();
                }
            }
        }, "EzModOpt-AtlasCacheWriter");
        writer.setDaemon(true);
        writer.setPriority(Thread.MIN_PRIORITY);
        writer.start();
    }

    private static Map<String, PendingEntry> drainPendingSnapshot() {
        Map<String, PendingEntry> batch = new HashMap<>(pendingWrites.size());
        for (String key : pendingWrites.keySet()) {
            PendingEntry pe = pendingWrites.remove(key);
            if (pe != null) {
                batch.put(key, pe);
            }
        }
        return batch;
    }

    private static synchronized void flushToDisk() throws IOException {
        Map<String, PendingEntry> batch = drainPendingSnapshot();
        boolean forceIndexRewrite = dirtyIndexNeedsRewrite.getAndSet(false);
        if ((batch.isEmpty() && !forceIndexRewrite) || activeFingerprint == null || cacheDir == null) {
            return;
        }
        long start = System.currentTimeMillis();
        File idxFile = new File(cacheDir, "atlas_v1.idx");
        File datFile = new File(cacheDir, "atlas_v1.dat");
        File tmpIdx = new File(cacheDir, "atlas_v1.idx.tmp");
        File tmpDat = new File(cacheDir, "atlas_v1.dat.tmp");

        boolean appendMode = readyForRead && idxFile.exists() && datFile.exists() && readChannel != null;
        int written = 0;

        if (appendMode) {
            closeReadChannel();
            if (!batch.isEmpty()) {
                try (FileOutputStream datFos = new FileOutputStream(datFile, true);
                     BufferedOutputStream datBos = new BufferedOutputStream(datFos, 1 << 18)) {
                    long offset = datFile.length();
                    for (Map.Entry<String, PendingEntry> e : batch.entrySet()) {
                        String k = e.getKey();
                        PendingEntry pe = e.getValue();
                        ByteBuffer bb = ByteBuffer.allocate(pe.pixels.length * 4).order(ByteOrder.LITTLE_ENDIAN);
                        bb.asIntBuffer().put(pe.pixels);
                        datBos.write(bb.array());
                        readIndex.put(k, new CacheIndexEntry(offset, pe.width, pe.height, pe.flags));
                        offset += bb.capacity();
                        written++;
                    }
                    datBos.flush();
                }
            }
            writeIndexFile(tmpIdx);
            if (idxFile.exists()) {
                idxFile.delete();
            }
            tmpIdx.renameTo(idxFile);
        } else {
            closeReadChannel();
            readIndex.clear();
            long offset = 0L;
            try (BufferedOutputStream datBos = new BufferedOutputStream(new FileOutputStream(tmpDat), 1 << 18)) {
                for (Map.Entry<String, PendingEntry> e : batch.entrySet()) {
                    PendingEntry pe = e.getValue();
                    ByteBuffer bb = ByteBuffer.allocate(pe.pixels.length * 4).order(ByteOrder.LITTLE_ENDIAN);
                    bb.asIntBuffer().put(pe.pixels);
                    datBos.write(bb.array());
                    readIndex.put(e.getKey(), new CacheIndexEntry(offset, pe.width, pe.height, pe.flags));
                    offset += bb.capacity();
                    written++;
                }
                datBos.flush();
            }
            writeIndexFile(tmpIdx);
            if (datFile.exists()) datFile.delete();
            if (idxFile.exists()) idxFile.delete();
            tmpDat.renameTo(datFile);
            tmpIdx.renameTo(idxFile);
        }

        openReadChannel(datFile);
        LOGGER.info(
            "Saved {} atlas entries to disk cache (total indexed: {}, elapsed: {} ms).",
            written, readIndex.size(), (System.currentTimeMillis() - start)
        );
    }

    private static void writeIndexFile(File target) throws IOException {
        try (DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(target), 1 << 16))) {
            dos.writeInt(MAGIC);
            dos.writeInt(FORMAT_VERSION);
            dos.writeUTF(activeFingerprint);
            dos.writeInt(readIndex.size());
            for (Map.Entry<String, CacheIndexEntry> e : readIndex.entrySet()) {
                dos.writeUTF(e.getKey());
                CacheIndexEntry v = e.getValue();
                dos.writeLong(v.offset);
                dos.writeInt(v.width);
                dos.writeInt(v.height);
                dos.writeInt(v.flags);
            }
            dos.flush();
        }
    }

    private static void loadExistingIndex() {
        File idxFile = new File(cacheDir, "atlas_v1.idx");
        File datFile = new File(cacheDir, "atlas_v1.dat");
        if (!idxFile.exists() || !datFile.exists()) {
            LOGGER.info("No existing disk atlas cache found; will build cache in background during first load.");
            readyForRead = false;
            return;
        }
        long start = System.currentTimeMillis();
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(idxFile), 1 << 16))) {
            int magic = dis.readInt();
            int ver = dis.readInt();
            if (magic != MAGIC || ver != FORMAT_VERSION) {
                LOGGER.info("Atlas cache format mismatch; rebuilding.");
                deleteCacheFiles();
                return;
            }
            String storedFp = dis.readUTF();
            if (!storedFp.equals(activeFingerprint)) {
                LOGGER.info("Modlist or resource pack changed; invalidating old atlas cache.");
                deleteCacheFiles();
                return;
            }
            int count = dis.readInt();
            readIndex.clear();
            for (int i = 0; i < count; i++) {
                String k = dis.readUTF();
                long offset = dis.readLong();
                int w = dis.readInt();
                int h = dis.readInt();
                int flags = dis.readInt();
                readIndex.put(k, new CacheIndexEntry(offset, w, h, flags));
            }
            openReadChannel(datFile);
            LOGGER.info(
                "Loaded {} cached atlas entries in {} ms (fingerprint matched).",
                count, (System.currentTimeMillis() - start)
            );
        } catch (Throwable t) {
            LOGGER.warn("Failed to read atlas cache index; rebuilding.", t);
            deleteCacheFiles();
            readyForRead = false;
        }
    }

    private static void openReadChannel(File datFile) throws IOException {
        closeReadChannel();
        if (datFile.exists()) {
            readChannel = FileChannel.open(datFile.toPath(), StandardOpenOption.READ);
            long size = readChannel.size();
            if (size > 0 && size <= Integer.MAX_VALUE) {
                try {
                    mappedData = readChannel.map(FileChannel.MapMode.READ_ONLY, 0, size);
                } catch (Throwable ignored) {
                    mappedData = null;
                }
            }
            readyForRead = true;
        }
    }

    private static void closeReadChannel() {
        readyForRead = false;
        mappedData = null;
        if (readChannel != null) {
            try {
                readChannel.close();
            } catch (IOException ignored) {
            }
            readChannel = null;
        }
    }

    private static void deleteCacheFiles() {
        closeReadChannel();
        readIndex.clear();
        if (cacheDir == null) return;
        new File(cacheDir, "atlas_v1.idx").delete();
        new File(cacheDir, "atlas_v1.dat").delete();
    }

    private static String computeFingerprint(File gameDir) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        hashDirectoryRecursive(md, new File(gameDir, "mods"), "");
        hashDirectoryRecursive(md, new File(gameDir, "resourcepacks"), "");
        File options = new File(gameDir, "options.txt");
        if (options.isFile()) {
            try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(options))) {
                byte[] data = new byte[(int) Math.min(options.length(), 65536)];
                int n = bis.read(data);
                if (n > 0) {
                    String text = new String(data, 0, n, StandardCharsets.UTF_8);
                    for (String line : text.split("\\r?\\n")) {
                        if (line.startsWith("resourcePacks:") || line.startsWith("mipmapLevels:")) {
                            md.update(line.getBytes(StandardCharsets.UTF_8));
                        }
                    }
                }
            }
        }
        byte[] digest = md.digest();
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(Character.forDigit((b >>> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private static void hashDirectoryRecursive(MessageDigest md, File dir, String prefix) {
        if (dir == null || !dir.isDirectory()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            String rel = prefix.isEmpty() ? f.getName() : (prefix + "/" + f.getName());
            if (f.isDirectory()) {
                md.update(("D:" + rel + "\n").getBytes(StandardCharsets.UTF_8));
                hashDirectoryRecursive(md, f, rel);
            } else if (f.isFile()) {
                String meta = "F:" + rel + ":" + f.length() + ":" + f.lastModified() + "\n";
                md.update(meta.getBytes(StandardCharsets.UTF_8));
                hashFileContentSample(md, f);
            }
        }
    }

    private static void hashFileContentSample(MessageDigest md, File file) {
        long len = file.length();
        if (len <= 0L) {
            return;
        }
        try {
            if (len <= FULL_HASH_THRESHOLD) {
                byte[] buf = new byte[(int) len];
                try (FileInputStream fis = new FileInputStream(file)) {
                    int read = 0;
                    while (read < buf.length) {
                        int n = fis.read(buf, read, buf.length - read);
                        if (n < 0) break;
                        read += n;
                    }
                    if (read > 0) {
                        md.update(buf, 0, read);
                    }
                }
            } else {
                byte[] buf = new byte[SAMPLE_CHUNK_BYTES];
                try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
                    int n1 = raf.read(buf);
                    if (n1 > 0) md.update(buf, 0, n1);

                    raf.seek(len / 2L);
                    int n2 = raf.read(buf);
                    if (n2 > 0) md.update(buf, 0, n2);

                    raf.seek(Math.max(0L, len - SAMPLE_CHUNK_BYTES));
                    int n3 = raf.read(buf);
                    if (n3 > 0) md.update(buf, 0, n3);
                }
            }
        } catch (IOException ignored) {
        }
    }

    public static int getIndexedCount() {
        return readIndex.size();
    }
}
