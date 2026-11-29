package com.ylnpf.ezmodopt.memory;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public final class HeapDeduplicator {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-HeapDedup");
    private static final AtomicBoolean executed = new AtomicBoolean(false);
    private static volatile int deduplicatedStrings = 0;

    private HeapDeduplicator() {}

    public static void runOnceOnClientThread() {
        if (!executed.compareAndSet(false, true)) {
            return;
        }
        long start = System.currentTimeMillis();
        int saved = 0;
        try {
            saved += deduplicateStringTranslateMap();
        } catch (Throwable t) {
            LOGGER.warn("Heap string deduplication aborted due to unexpected error", t);
        }
        deduplicatedStrings = saved;
        LOGGER.info(
            "Heap string deduplication completed on client thread: {} duplicate strings consolidated in {} ms.",
            saved, (System.currentTimeMillis() - start)
        );
    }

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
                    if (!Modifier.isStatic(f.getModifiers())) {
                        continue;
                    }
                    try {
                        f.setAccessible(true);
                        Object instance = f.get(null);
                        if (instance != null && instance.getClass().getName().endsWith("StringTranslate")) {
                            saved += internStringMapsOnObject(instance, pool);
                        } else if (instance instanceof Map) {
                            saved += internStringMap((Map<?, ?>) instance, pool, clsName + "." + f.getName());
                        }
                    } catch (Throwable t) {
                        LOGGER.debug("Skipping inaccessible static field {}.{}: {}", clsName, f.getName(), t.toString());
                    }
                }
            } catch (ClassNotFoundException e) {
                LOGGER.debug("Language class not found for deduplication: {}", clsName);
            } catch (Throwable t) {
                LOGGER.warn("Failed to inspect class {} for string deduplication", clsName, t);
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
                    saved += internStringMap((Map<?, ?>) val, pool, target.getClass().getSimpleName() + "." + f.getName());
                }
            } catch (Throwable t) {
                LOGGER.debug("Skipping inaccessible field {}.{}: {}", target.getClass().getSimpleName(), f.getName(), t.toString());
            }
        }
        return saved;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static int internStringMap(Map map, HashMap<String, String> pool, String sourceName) {
        int saved = 0;
        if (map == null || map.isEmpty()) {
            return 0;
        }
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
                    } catch (UnsupportedOperationException uoe) {
                        LOGGER.debug("Map {} is unmodifiable; stopping deduplication on this map.", sourceName);
                        break;
                    } catch (Throwable t) {
                        LOGGER.debug("Failed to update entry in {}: {}", sourceName, t.toString());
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
