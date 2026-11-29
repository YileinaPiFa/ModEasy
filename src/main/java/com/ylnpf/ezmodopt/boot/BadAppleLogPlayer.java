package com.ylnpf.ezmodopt.boot;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;

public final class BadAppleLogPlayer {

    private static final Logger LOGGER = LogManager.getLogger("BadApple");
    private static final AtomicBoolean started = new AtomicBoolean(false);
    private static volatile boolean stopRequested = false;

    private BadAppleLogPlayer() {}

    public static void startIfEnabled(File gameDir) {
        if (!started.compareAndSet(false, true)) {
            return;
        }
        String profile = "standard";
        int targetFps = 10;
        boolean enabled = true;

        if (gameDir != null) {
            File cfg = new File(new File(gameDir, "config"), "ezmodopt.cfg");
            if (cfg.isFile()) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(cfg), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String trimmed = line.trim();
                        if (trimmed.startsWith("B:enableBadAppleLog=")) {
                            enabled = Boolean.parseBoolean(trimmed.substring("B:enableBadAppleLog=".length()).trim());
                        } else if (trimmed.startsWith("S:badAppleProfile=")) {
                            profile = trimmed.substring("S:badAppleProfile=".length()).trim().toLowerCase();
                        } else if (trimmed.startsWith("I:badAppleFps=")) {
                            try {
                                targetFps = Integer.parseInt(trimmed.substring("I:badAppleFps=".length()).trim());
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        if (!enabled || "off".equals(profile) || "none".equals(profile)) {
            return;
        }

        final String selectedProfile = ("wide".equals(profile) || "compact".equals(profile)) ? profile : "standard";
        final int fps = Math.max(2, Math.min(24, targetFps));

        Thread player = new Thread(() -> runPlayback(selectedProfile, fps), "EzModOpt-BadApple");
        player.setDaemon(true);
        player.setPriority(Thread.MIN_PRIORITY);
        player.start();
    }

    public static void stop() {
        stopRequested = true;
    }

    private static void runPlayback(String profile, int targetFps) {
        String resourcePath = "/assets/ezmodopt/badapple/" + profile + ".rle.gz";
        try (InputStream raw = BadAppleLogPlayer.class.getResourceAsStream(resourcePath)) {
            if (raw == null) {
                return;
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8), 1 << 15)) {
                String header = br.readLine();
                if (header == null) {
                    return;
                }
                String[] parts = header.split(",");
                if (parts.length < 4) {
                    return;
                }
                int width = Integer.parseInt(parts[0].trim());
                int height = Integer.parseInt(parts[1].trim());
                int srcFps = Math.max(1, Integer.parseInt(parts[2].trim()));
                int totalFrames = Integer.parseInt(parts[3].trim());

                long frameIntervalNs = 1_000_000_000L / targetFps;
                long startNs = System.nanoTime();
                int frameIndex = 0;
                String line;
                StringBuilder frameBuf = new StringBuilder((width + 2) * (height + 2));

                while (!stopRequested && (line = br.readLine()) != null) {
                    long dueNs = startNs + (long) frameIndex * frameIntervalNs;
                    long nowNs = System.nanoTime();
                    if (dueNs > nowNs) {
                        long sleepMs = (dueNs - nowNs) / 1_000_000L;
                        if (sleepMs > 1L) {
                            try {
                                Thread.sleep(sleepMs);
                            } catch (InterruptedException ie) {
                                break;
                            }
                        }
                    }
                    if (stopRequested) {
                        break;
                    }

                    long currentSec = (frameIndex / srcFps);
                    long totalSec = (totalFrames / srcFps);
                    frameBuf.setLength(0);
                    frameBuf.append('\n');
                    frameBuf.append(String.format(
                        "==== [Bad Apple %02d:%02d / %02d:%02d | %s] ====\n",
                        currentSec / 60, currentSec % 60, totalSec / 60, totalSec % 60, profile
                    ));
                    decodeRleIntoLines(line, width, height, frameBuf);
                    LOGGER.info(frameBuf.toString());
                    frameIndex++;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void decodeRleIntoLines(String encoded, int width, int height, StringBuilder out) {
        int col = 0;
        int row = 0;
        int len = encoded.length();
        int i = 0;
        while (i < len && row < height) {
            int count = 0;
            while (i < len) {
                char c = encoded.charAt(i);
                if (c >= '0' && c <= '9') {
                    count = count * 10 + (c - '0');
                    i++;
                } else {
                    break;
                }
            }
            if (i >= len) {
                break;
            }
            char ch = encoded.charAt(i++);
            if (count <= 0) {
                count = 1;
            }
            for (int k = 0; k < count && row < height; k++) {
                out.append(ch);
                col++;
                if (col >= width) {
                    out.append('\n');
                    col = 0;
                    row++;
                }
            }
        }
    }
}
