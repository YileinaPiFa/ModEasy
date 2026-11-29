package com.ylnpf.ezmodopt.boot;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class BackgroundBootstrapManager {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-Bootstrap");

    private static volatile long processBootTimeMs = System.currentTimeMillis();
    private static volatile long mainMenuReachedMs = 0L;
    private static final AtomicBoolean mainMenuReached = new AtomicBoolean(false);
    private static final AtomicInteger pendingCount = new AtomicInteger(0);

    private static final List<Thread> activeWorkerThreads = new CopyOnWriteArrayList<>();
    private static final List<CompletableFuture<Void>> trackedFutures = new CopyOnWriteArrayList<>();

    private BackgroundBootstrapManager() {}

    public static void markEarlyBootStart() {
        processBootTimeMs = System.currentTimeMillis();
    }

    public static CompletableFuture<Void> submitTask(String name, Runnable task) {
        pendingCount.incrementAndGet();
        CompletableFuture<Void> future = new CompletableFuture<>();
        trackedFutures.add(future);

        Thread worker = new Thread(() -> {
            long start = System.currentTimeMillis();
            try {
                task.run();
                future.complete(null);
            } catch (Throwable t) {
                LOGGER.warn("Deferred background task '{}' encountered an error", name, t);
                future.complete(null);
            } finally {
                activeWorkerThreads.remove(Thread.currentThread());
                int left = pendingCount.decrementAndGet();
                LOGGER.info(
                    "Deferred task '{}' finished in {} ms (remaining: {}).",
                    name, (System.currentTimeMillis() - start), left
                );
            }
        }, "EzModOpt-Bg-" + name);

        worker.setDaemon(true);
        worker.setPriority(mainMenuReached.get() ? Thread.MAX_PRIORITY : Thread.NORM_PRIORITY);
        activeWorkerThreads.add(worker);
        worker.start();
        return future;
    }

    public static CompletableFuture<Void> submitChainedTask(
        String name, CompletableFuture<Void> dependency, Runnable task
    ) {
        if (dependency == null || dependency.isDone()) {
            return submitTask(name, task);
        }
        pendingCount.incrementAndGet();
        CompletableFuture<Void> future = new CompletableFuture<>();
        trackedFutures.add(future);

        dependency.whenComplete((ignored, err) -> {
            Thread worker = new Thread(() -> {
                long start = System.currentTimeMillis();
                try {
                    task.run();
                    future.complete(null);
                } catch (Throwable t) {
                    LOGGER.warn("Deferred chained task '{}' encountered an error", name, t);
                    future.complete(null);
                } finally {
                    activeWorkerThreads.remove(Thread.currentThread());
                    int left = pendingCount.decrementAndGet();
                    LOGGER.info(
                        "Deferred task '{}' finished in {} ms (remaining: {}).",
                        name, (System.currentTimeMillis() - start), left
                    );
                }
            }, "EzModOpt-Bg-" + name);

            worker.setDaemon(true);
            worker.setPriority(mainMenuReached.get() ? Thread.MAX_PRIORITY : Thread.NORM_PRIORITY);
            activeWorkerThreads.add(worker);
            worker.start();
        });
        return future;
    }

    public static void onMainMenuReached() {
        if (!mainMenuReached.compareAndSet(false, true)) {
            return;
        }
        mainMenuReachedMs = System.currentTimeMillis();
        BadAppleLogPlayer.stop();

        int boosted = 0;
        for (Thread t : activeWorkerThreads) {
            if (t != null && t.isAlive()) {
                try {
                    t.setPriority(Thread.MAX_PRIORITY);
                    boosted++;
                } catch (Throwable ignored) {
                }
            }
        }
        LOGGER.info(
            "Main menu reached in {}s. Boosted {} remaining background task(s) to MAX_PRIORITY.",
            String.format("%.1f", getMainMenuElapsedSeconds()), boosted
        );
    }

    public static void awaitAllBeforeJoin(long timeoutMs) {
        if (isAllDone()) {
            return;
        }
        long start = System.currentTimeMillis();
        for (Thread t : activeWorkerThreads) {
            if (t != null && t.isAlive()) {
                try {
                    t.setPriority(Thread.MAX_PRIORITY);
                } catch (Throwable ignored) {
                }
            }
        }
        try {
            CompletableFuture<?>[] arr = trackedFutures.toArray(new CompletableFuture<?>[0]);
            CompletableFuture.allOf(arr).get(timeoutMs, TimeUnit.MILLISECONDS);
            long waited = System.currentTimeMillis() - start;
            if (waited > 10L) {
                LOGGER.info("Pre-join safety barrier finished waiting in {} ms.", waited);
            }
        } catch (Throwable t) {
            LOGGER.warn("Pre-join safety barrier timed out after {} ms (continuing safely).", timeoutMs);
        }
    }

    public static boolean isAllDone() {
        return pendingCount.get() <= 0;
    }

    public static int getPendingCount() {
        return Math.max(0, pendingCount.get());
    }

    public static double getMainMenuElapsedSeconds() {
        long end = mainMenuReachedMs > 0L ? mainMenuReachedMs : System.currentTimeMillis();
        return Math.max(0.1d, (end - processBootTimeMs) / 1000.0d);
    }
}
