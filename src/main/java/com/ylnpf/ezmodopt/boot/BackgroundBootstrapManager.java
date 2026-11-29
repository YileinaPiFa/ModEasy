package com.ylnpf.ezmodopt.boot;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class BackgroundBootstrapManager {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-Bootstrap");

    public enum WaitResult {
        DONE,
        DONE_WITH_ERRORS,
        TIMED_OUT
    }

    private static final class TrackedTask {
        final String name;
        final boolean critical;
        final CompletableFuture<Void> future;

        TrackedTask(String name, boolean critical, CompletableFuture<Void> future) {
            this.name = name;
            this.critical = critical;
            this.future = future;
        }
    }

    private static volatile long processBootTimeMs = System.currentTimeMillis();
    private static volatile long mainMenuReachedMs = 0L;
    private static final AtomicBoolean mainMenuReached = new AtomicBoolean(false);
    private static final AtomicInteger pendingCount = new AtomicInteger(0);
    private static final AtomicInteger failedCount = new AtomicInteger(0);

    private static final List<Thread> activeWorkerThreads = new CopyOnWriteArrayList<>();
    private static final List<TrackedTask> trackedTasks = new CopyOnWriteArrayList<>();
    private static final List<String> failedTaskNames = new CopyOnWriteArrayList<>();

    private BackgroundBootstrapManager() {}

    public static void markEarlyBootStart() {
        processBootTimeMs = System.currentTimeMillis();
    }

    public static CompletableFuture<Void> submitTask(String name, Runnable task) {
        return submitTask(name, false, task);
    }

    public static CompletableFuture<Void> submitTask(String name, boolean critical, Runnable task) {
        pendingCount.incrementAndGet();
        CompletableFuture<Void> future = new CompletableFuture<>();
        trackedTasks.add(new TrackedTask(name, critical, future));

        Thread worker = new Thread(() -> {
            long start = System.currentTimeMillis();
            try {
                task.run();
                future.complete(null);
            } catch (Throwable t) {
                failedCount.incrementAndGet();
                failedTaskNames.add(name);
                LOGGER.error("Deferred background task '{}' failed", name, t);
                future.completeExceptionally(t);
            } finally {
                activeWorkerThreads.remove(Thread.currentThread());
                int left = pendingCount.decrementAndGet();
                LOGGER.info(
                    "Deferred task '{}' finished in {} ms (remaining: {}, failed: {}).",
                    name, (System.currentTimeMillis() - start), left, failedCount.get()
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
        return submitChainedTask(name, false, dependency, task);
    }

    public static CompletableFuture<Void> submitChainedTask(
        String name, boolean critical, CompletableFuture<Void> dependency, Runnable task
    ) {
        if (dependency == null || (dependency.isDone() && !dependency.isCompletedExceptionally())) {
            return submitTask(name, critical, task);
        }
        pendingCount.incrementAndGet();
        CompletableFuture<Void> future = new CompletableFuture<>();
        trackedTasks.add(new TrackedTask(name, critical, future));

        dependency.whenComplete((ignored, err) -> {
            if (err != null) {
                failedCount.incrementAndGet();
                failedTaskNames.add(name);
                pendingCount.decrementAndGet();
                LOGGER.error("Skipped chained task '{}' because prerequisite failed", name, err);
                future.completeExceptionally(err);
                return;
            }
            Thread worker = new Thread(() -> {
                long start = System.currentTimeMillis();
                try {
                    task.run();
                    future.complete(null);
                } catch (Throwable t) {
                    failedCount.incrementAndGet();
                    failedTaskNames.add(name);
                    LOGGER.error("Deferred chained task '{}' failed", name, t);
                    future.completeExceptionally(t);
                } finally {
                    activeWorkerThreads.remove(Thread.currentThread());
                    int left = pendingCount.decrementAndGet();
                    LOGGER.info(
                        "Deferred task '{}' finished in {} ms (remaining: {}, failed: {}).",
                        name, (System.currentTimeMillis() - start), left, failedCount.get()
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

    public static WaitResult awaitAllBeforeJoin(long timeoutMs) {
        if (isAllDone()) {
            return hasFailures() ? WaitResult.DONE_WITH_ERRORS : WaitResult.DONE;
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

        List<CompletableFuture<Void>> pending = new ArrayList<>();
        for (TrackedTask tt : trackedTasks) {
            if (!tt.future.isDone()) {
                pending.add(tt.future.handle((v, ex) -> null));
            }
        }

        if (!pending.isEmpty()) {
            try {
                CompletableFuture.allOf(pending.toArray(new CompletableFuture<?>[0])).get(timeoutMs, TimeUnit.MILLISECONDS);
                long waited = System.currentTimeMillis() - start;
                if (waited > 10L) {
                    LOGGER.info("Pre-join safety barrier finished waiting in {} ms.", waited);
                }
            } catch (Throwable t) {
                List<String> stillRunning = new ArrayList<>();
                for (TrackedTask tt : trackedTasks) {
                    if (!tt.future.isDone()) {
                        stillRunning.add(tt.name + (tt.critical ? "[critical]" : ""));
                    }
                }
                LOGGER.warn(
                    "Pre-join safety barrier timed out after {} ms; still running: {}",
                    timeoutMs, stillRunning
                );
                return WaitResult.TIMED_OUT;
            }
        }

        if (hasFailures()) {
            LOGGER.warn("Background bootstrap completed with {} failed task(s): {}", failedCount.get(), failedTaskNames);
            return WaitResult.DONE_WITH_ERRORS;
        }
        return WaitResult.DONE;
    }

    public static boolean isAllDone() {
        return pendingCount.get() <= 0;
    }

    public static boolean hasFailures() {
        return failedCount.get() > 0;
    }

    public static int getFailedCount() {
        return failedCount.get();
    }

    public static List<String> getFailedTaskNames() {
        return new ArrayList<>(failedTaskNames);
    }

    public static int getPendingCount() {
        return Math.max(0, pendingCount.get());
    }

    public static double getMainMenuElapsedSeconds() {
        long end = mainMenuReachedMs > 0L ? mainMenuReachedMs : System.currentTimeMillis();
        return Math.max(0.1d, (end - processBootTimeMs) / 1000.0d);
    }
}
