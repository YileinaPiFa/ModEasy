package com.ylnpf.ezmodopt.boot;

import java.util.concurrent.CompletableFuture;

public final class OmniOcularAsyncBridge {

    private static volatile CompletableFuture<Void> initFuture;

    private OmniOcularAsyncBridge() {}

    public static synchronized void submitInitTask(Runnable task) {
        initFuture = BackgroundBootstrapManager.submitTask("OmniOcularInit", false, () -> {
            long start = System.currentTimeMillis();
            try {
                task.run();
            } finally {
                BootProfiler.recordOmniOcularAsync(System.currentTimeMillis() - start);
            }
        });
    }

    public static synchronized void submitPostInitTask(Runnable task) {
        BackgroundBootstrapManager.submitChainedTask("OmniOcularPostInit", false, initFuture, () -> {
            long start = System.currentTimeMillis();
            try {
                task.run();
            } finally {
                BootProfiler.recordOmniOcularAsync(System.currentTimeMillis() - start);
            }
        });
    }

    public static void awaitIfPending(long timeoutMs) {
        BackgroundBootstrapManager.awaitAllBeforeJoin(timeoutMs);
    }
}
