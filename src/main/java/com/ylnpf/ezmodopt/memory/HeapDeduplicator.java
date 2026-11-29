package com.ylnpf.ezmodopt.memory;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class HeapDeduplicator {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-HeapDedup");
    private static final AtomicBoolean executed = new AtomicBoolean(false);
    private static volatile int deduplicatedStrings = 0;

    private HeapDeduplicator() {}

    public static void runOnceAsync() {
        if (!executed.compareAndSet(false, true)) {
            return;
        }
        Thread t = new Thread(() -> {
            long start = System.currentTimeMillis();
            int saved = 0;
            try {
                saved += deduplicateStringTranslateMap();
            } catch (Throwable ignored) {
            }
            deduplicatedStrings = saved;
            if (saved > 0) {
                LOGGER.info("Heap string deduplication consolidated {} duplicate strings in {} ms.", saved, (System.currentTimeMillis() - start));
            }
        }, "EzModOpt-HeapDedup");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    @SuppressWarnings("unchecked")
    private static int deduplicateStringTranslateMap() {
        int saved = 0;
        String[] classCandidates = new String[] {
            "net.minecraft.util.StringTranslate",
            "net.minecraft.util.StatCollector"
        };
        HashMap<String, String> pool = new HashMap<>(16384);
        for (String clsName : classCandidates) {
            try {
                Class<?> cls = Class.forName(clsName);
                for (Field f : cls.getDeclaredFields()) {
                    f.setAccessible(true);
                    Object instance = null;
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                        instance = f.get(null);
                    }
                    if (instance != null && instance.getClass().getName().endsWith("StringTranslate")) {
                        saved += internStringMapsOnObject(instance, pool);
                    } else if (instance instanceof Map) {
                        saved += internStringMap((Map<?, ?>) instance, pool);
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        pool.clear();
        return saved;
    }

    private static int internStringMapsOnObject(Object target, HashMap<String, String> pool) {
        int saved = 0;
        for (Field f : target.getClass().getDeclaredFields()) {
            try {
                f.setAccessible(true);
                Object val = f.get(target);
                if (val instanceof Map) {
                    saved += internStringMap((Map<?, ?>) val, pool);
                }
            } catch (Throwable ignored) {
            }
        }
        return saved;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static int internStringMap(Map map, HashMap<String, String> pool) {
        int saved = 0;
        if (map == null || map.isEmpty()) {
            return 0;
        }
        synchronized (map) {
            for (Object obj : map.entrySet()) {
                Map.Entry e = (Map.Entry) obj;
                Object v = e.getValue();
                if (v instanceof String) {
                    String s = (String) v;
                    String existing = pool.get(s);
                    if (existing == null) {
                        pool.put(s, s);
                    } else if (existing != s) {
                        try {
                            e.setValue(existing);
                            saved++;
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        }
        return saved;
    }

    public static int getDeduplicatedStrings() {
        return deduplicatedStrings;
    }
}
