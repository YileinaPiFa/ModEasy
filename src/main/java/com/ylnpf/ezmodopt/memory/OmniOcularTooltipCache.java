package com.ylnpf.ezmodopt.memory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public final class OmniOcularTooltipCache {

    private static final long TTL_MS = 120L;
    private static final int MAX_ENTRIES = 64;

    private static final class CacheEntry {
        final List<String> lines;
        final long expireAtMs;

        CacheEntry(List<String> lines, long expireAtMs) {
            this.lines = lines;
            this.expireAtMs = expireAtMs;
        }
    }

    private static final Map<String, CacheEntry> cache = Collections.synchronizedMap(
        new LinkedHashMap<String, CacheEntry>(MAX_ENTRIES + 1, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                return size() > MAX_ENTRIES;
            }
        }
    );

    private static final AtomicLong hits = new AtomicLong(0L);
    private static final AtomicLong misses = new AtomicLong(0L);

    private OmniOcularTooltipCache() {}

    public static List<String> get(String key) {
        if (key == null) return null;
        CacheEntry entry = cache.get(key);
        if (entry != null && System.currentTimeMillis() <= entry.expireAtMs) {
            hits.incrementAndGet();
            return entry.lines;
        }
        misses.incrementAndGet();
        return null;
    }

    public static void put(String key, List<String> lines) {
        if (key == null || lines == null) return;
        cache.put(key, new CacheEntry(lines, System.currentTimeMillis() + TTL_MS));
    }

    public static void clear() {
        cache.clear();
    }

    public static long getHits() {
        return hits.get();
    }

    public static long getMisses() {
        return misses.get();
    }
}
