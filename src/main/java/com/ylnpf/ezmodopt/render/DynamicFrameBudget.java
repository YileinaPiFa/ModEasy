package com.ylnpf.ezmodopt.render;

public final class DynamicFrameBudget {

    private static final int WINDOW = 60;
    private static final long[] frameTimesNs = new long[WINDOW];
    private static int cursor = 0;
    private static int filled = 0;
    private static long lastFrameNs = 0L;

    private static volatile double avgFrameMs = 16.67d;
    private static volatile double estimatedFps = 60.0d;

    private DynamicFrameBudget() {}

    public static void onRenderFrameStart() {
        long now = System.nanoTime();
        if (lastFrameNs > 0L) {
            long dt = now - lastFrameNs;
            if (dt > 100_000L && dt < 500_000_000L) {
                frameTimesNs[cursor] = dt;
                cursor = (cursor + 1) % WINDOW;
                if (filled < WINDOW) {
                    filled++;
                }
                if ((cursor & 7) == 0 && filled >= 8) {
                    recompute();
                }
            }
        }
        lastFrameNs = now;
    }

    private static void recompute() {
        long sum = 0L;
        for (int i = 0; i < filled; i++) {
            sum += frameTimesNs[i];
        }
        double meanMs = (sum / (double) filled) / 1_000_000.0d;
        avgFrameMs = meanMs;
        estimatedFps = meanMs > 0.1d ? (1000.0d / meanMs) : 240.0d;
    }

    public static double getAvgFrameMs() {
        return avgFrameMs;
    }

    public static double getEstimatedFps() {
        return estimatedFps;
    }
}
