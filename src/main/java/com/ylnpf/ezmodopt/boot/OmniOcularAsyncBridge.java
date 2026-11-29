package com.ylnpf.ezmodopt.boot;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.CompletableFuture;

public final class OmniOcularAsyncBridge {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-OmniOcular");
    private static volatile CompletableFuture<Void> initFuture;

    private OmniOcularAsyncBridge() {}

    public static synchronized void submitInitTask(Runnable task) {
        initFuture = BackgroundBootstrapManager.submitTask("OmniOcularInit", () -> {
            long start = System.currentTimeMillis();
            try {
                task.run();
            } finally {
                BootProfiler.recordOmniOcularAsync(System.currentTimeMillis() - start);
            }
        });
    }

    public static synchronized void submitPostInitTask(Runnable task) {
        BackgroundBootstrapManager.submitChainedTask("OmniOcularPostInit", initFuture, () -> {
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
