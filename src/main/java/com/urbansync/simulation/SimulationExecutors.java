package com.urbansync.simulation;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Factory and shutdown helper for the bounded simulation worker pool.
 *
 * <p>The pool has a fixed number of threads and a bounded queue; when the queue is full
 * new work is rejected (and reported to the user as "busy") instead of piling up and
 * exhausting server memory. Threads are daemon threads with recognisable names.</p>
 */
public final class SimulationExecutors {

    private static final Logger LOG = Logger.getLogger(SimulationExecutors.class.getName());
    public static final int QUEUE_CAPACITY = 64;

    private SimulationExecutors() {
    }

    public static ExecutorService newBoundedPool(int threads) {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be >= 1");
        }
        AtomicInteger counter = new AtomicInteger();
        ThreadFactory factory = runnable -> {
            Thread t = new Thread(runnable, "urbansync-sim-" + counter.incrementAndGet());
            t.setDaemon(true);
            return t;
        };
        return new ThreadPoolExecutor(threads, threads, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(QUEUE_CAPACITY), factory, new ThreadPoolExecutor.AbortPolicy());
    }

    /** Orderly shutdown: stop accepting work, wait briefly, then interrupt anything still running. */
    public static void shutdown(ExecutorService executor, long timeoutSeconds) {
        if (executor == null) {
            return;
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
                LOG.warning("Simulation tasks did not finish in time; interrupting them");
                executor.shutdownNow();
                if (!executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
                    LOG.severe("Simulation pool did not terminate");
                }
            }
        } catch (InterruptedException e) {
            LOG.log(Level.WARNING, "Interrupted while shutting down the simulation pool", e);
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
