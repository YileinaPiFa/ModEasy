package com.ylnpf.ezmodopt.boot;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class BootProfiler {

    private static final long CLASSLOAD_TIME_MS = System.currentTimeMillis();
    private static volatile long preInitMs = 0L;
    private static volatile long loadCompleteMs = 0L;

    private static final AtomicLong omniOcularSavedMs = new AtomicLong(0L);
    private static volatile boolean omniOcularAsyncUsed = false;

    private static volatile boolean mcefLazySkipped = false;
    private static final AtomicInteger atlasCacheHits = new AtomicInteger(0);
    private static final AtomicInteger atlasCacheMisses = new AtomicInteger(0);
    private static final AtomicLong atlasSavedEstimateMs = new AtomicLong(0L);

    private BootProfiler() {}

    public static void markModPreInit() {
        preInitMs = System.currentTimeMillis();
    }

    public static void markLoadComplete() {
        loadCompleteMs = System.currentTimeMillis();
    }

    public static void recordOmniOcularAsync(long backgroundMs) {
        omniOcularAsyncUsed = true;
        omniOcularSavedMs.addAndGet(backgroundMs);
    }

    public static void markMcefLazySkipped() {
        mcefLazySkipped = true;
    }

    public static void recordAtlasHit() {
        atlasCacheHits.incrementAndGet();
    }

    public static void recordAtlasMiss() {
        atlasCacheMisses.incrementAndGet();
    }

    public static void addAtlasSavedMs(long ms) {
        atlasSavedEstimateMs.addAndGet(ms);
    }

    public static int getAtlasCacheHits() {
        return atlasCacheHits.get();
    }

    public static int getAtlasCacheMisses() {
        return atlasCacheMisses.get();
    }

    public static boolean isMcefLazySkipped() {
        return mcefLazySkipped;
    }

    public static boolean isOmniOcularAsyncUsed() {
        return omniOcularAsyncUsed;
    }

    public static long getOmniOcularSavedMs() {
        return omniOcularSavedMs.get();
    }

    public static long getTotalTrackedMs() {
        long end = loadCompleteMs > 0 ? loadCompleteMs : System.currentTimeMillis();
        return Math.max(0L, end - CLASSLOAD_TIME_MS);
    }

    public static String buildSummaryLine() {
        int hits = atlasCacheHits.get();
        int misses = atlasCacheMisses.get();
        int total = hits + misses;
        double hitRate = total > 0 ? (hits * 100.0d / total) : 0.0d;
        return String.format(
            "BootTurbo Summary | AtlasCache: %d/%d (%.1f%%) | OmniOcularAsync: %s (bg %.2fs) | MCEF2Lazy: %s",
            hits, total, hitRate,
            omniOcularAsyncUsed ? "ON" : "OFF",
            omniOcularSavedMs.get() / 1000.0d,
            mcefLazySkipped ? "DEFERRED" : "ACTIVE"
        );
    }
}
