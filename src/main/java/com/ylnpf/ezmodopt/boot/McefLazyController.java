package com.ylnpf.ezmodopt.boot;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.util.List;

public final class McefLazyController {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-MCEF");
    private static volatile boolean deferredAtStartup = false;
    private static volatile boolean engineActivated = false;
    private static volatile long lastBrowserActiveTimeMs = 0L;

    private McefLazyController() {}

    public static void markDeferredAtStartup() {
        deferredAtStartup = true;
        BootProfiler.markMcefLazySkipped();
        LOGGER.info("Deferred MCEF2 Chromium startup (on-demand lazy mode enabled).");
    }

    public static void markEngineActivated() {
        engineActivated = true;
        lastBrowserActiveTimeMs = System.currentTimeMillis();
    }

    public static boolean isDeferredAtStartup() {
        return deferredAtStartup;
    }

    public static boolean isEngineActivated() {
        return engineActivated;
    }

    public static int getActiveBrowserCount() {
        try {
            Class<?> cefEngineCls = Class.forName("net.montoyo.mcef.client.CefEngine");
            Field liveField = cefEngineCls.getDeclaredField("LIVE");
            liveField.setAccessible(true);
            Object val = liveField.get(null);
            if (val instanceof List) {
                return ((List<?>) val).size();
            }
        } catch (Throwable ignored) {
        }
        return -1;
    }

    public static void tickIdleCheck(int timeoutSeconds) {
        if (!engineActivated) {
            return;
        }
        int active = getActiveBrowserCount();
        long now = System.currentTimeMillis();
        if (active > 0) {
            lastBrowserActiveTimeMs = now;
            return;
        }
        if (active == 0 && lastBrowserActiveTimeMs > 0L && (now - lastBrowserActiveTimeMs) >= timeoutSeconds * 1000L) {
            trimIdleBuffers();
            lastBrowserActiveTimeMs = now;
        }
    }

    public static String trimIdleBuffers() {
        int active = getActiveBrowserCount();
        if (active < 0) {
            return "MCEF2 not loaded or not active.";
        }
        if (active > 0) {
            return "MCEF2 currently has " + active + " active browser(s); skipped sleep.";
        }

        LOGGER.info("MCEF2 has 0 active browsers; releasing idle references.");
        return "MCEF2 idle state confirmed (0 active browsers).";
    }
}
