package com.ylnpf.ezmodopt.memory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

public final class OmniOcularTooltipCache {

    private static final long TTL_MS = 120L;
    private static final int MAX_ENTRIES = 64;

    public static final class CacheKey {
        private final int patternMapIdentity;
        private final String id;
        private final String nbtSnapshot;
        private final int playerIdentity;
        private final String playerEquipSnapshot;
        private final int hashCode;

        public CacheKey(Object patternMap, String id, Object nbt, Object player) {
            this.patternMapIdentity = System.identityHashCode(patternMap);
            this.id = id;
            this.nbtSnapshot = nbt != null ? nbt.toString() : "";
            this.playerIdentity = System.identityHashCode(player);
            this.playerEquipSnapshot = extractPlayerEquipSnapshot(player);
            this.hashCode = Objects.hash(
                this.patternMapIdentity,
                this.id,
                this.nbtSnapshot,
                this.playerIdentity,
                this.playerEquipSnapshot
            );
        }

        @Override
        public int hashCode() {
            return this.hashCode;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CacheKey)) return false;
            CacheKey other = (CacheKey) o;
            return this.patternMapIdentity == other.patternMapIdentity
                && this.playerIdentity == other.playerIdentity
                && Objects.equals(this.id, other.id)
                && Objects.equals(this.playerEquipSnapshot, other.playerEquipSnapshot)
                && Objects.equals(this.nbtSnapshot, other.nbtSnapshot);
        }
    }

    private static final class CacheEntry {
        final List<String> lines;
        final long expireAtMs;

        CacheEntry(List<String> lines, long expireAtMs) {
            this.lines = new ArrayList<>(lines);
            this.expireAtMs = expireAtMs;
        }
    }

    private static final Map<CacheKey, CacheEntry> cache = Collections.synchronizedMap(
        new LinkedHashMap<CacheKey, CacheEntry>(MAX_ENTRIES + 1, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<CacheKey, CacheEntry> eldest) {
                return size() > MAX_ENTRIES;
            }
        }
    );

    private static final AtomicLong hits = new AtomicLong(0L);
    private static final AtomicLong misses = new AtomicLong(0L);

    private OmniOcularTooltipCache() {}

    public static List<String> get(CacheKey key) {
        if (key == null) return null;
        CacheEntry entry = cache.get(key);
        if (entry != null && System.currentTimeMillis() <= entry.expireAtMs) {
            hits.incrementAndGet();
            return new ArrayList<>(entry.lines);
        }
        misses.incrementAndGet();
        return null;
    }

    public static void put(CacheKey key, List<String> lines) {
        if (key == null || lines == null || lines.isEmpty()) return;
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

    private static String extractPlayerEquipSnapshot(Object player) {
        if (player == null) {
            return "";
        }
        try {
            Field invField = findField(player.getClass(), "field_71071_by");
            if (invField == null) {
                return "";
            }
            Object inv = invField.get(player);
            if (inv == null) {
                return "";
            }
            Field slotField = findField(inv.getClass(), "field_70461_c");
            int slot = slotField != null ? slotField.getInt(inv) : -1;
            Method getCurrent = inv.getClass().getMethod("func_70448_g");
            Object held = getCurrent.invoke(inv);
            return slot + ":" + (held != null ? held.toString() : "empty");
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static Field findField(Class<?> cls, String name) {
        Class<?> cur = cls;
        while (cur != null && cur != Object.class) {
            try {
                Field f = cur.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }
}
