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
            checkIdleStatus();
            lastBrowserActiveTimeMs = now;
        }
    }

    public static String checkIdleStatus() {
        int active = getActiveBrowserCount();
        if (active < 0) {
            return "MCEF2 \u672a\u52a0\u8f7d\u6216\u5c1a\u672a\u542f\u52a8\u3002";
        }
        if (active > 0) {
            return "MCEF2 \u5f53\u524d\u6709 " + active + " \u4e2a\u6d3b\u8dc3\u6d4f\u89c8\u5668\u3002";
        }
        LOGGER.info("MCEF2 idle check: 0 active browsers (CefApp kept alive as CEF cannot re-initialize in-process).");
        return "MCEF2 \u5f53\u524d\u5904\u4e8e\u95f2\u7f6e\u72b6\u6001 (0 \u4e2a\u6d3b\u8dc3\u6d4f\u89c8\u5668\uff1bCEF \u4e0d\u652f\u6301\u540c\u8fdb\u7a0b\u91cd\u542f\uff0c\u4ec5\u505a\u72b6\u6001\u68c0\u6d4b)\u3002";
    }
}
