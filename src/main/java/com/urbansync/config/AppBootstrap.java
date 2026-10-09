package com.urbansync.config;

import com.urbansync.exception.ConfigurationException;

import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Holds the application's startup state. If the database is not reachable when Tomcat
 * starts, the application does not crash: it serves a clear diagnostic page and retries
 * initialisation at most every {@link #RETRY_INTERVAL_MS} ms, so fixing MySQL is enough
 * (no redeploy required).
 */
public final class AppBootstrap {

    public static final String ATTRIBUTE = "urbansync.bootstrap";
    static final long RETRY_INTERVAL_MS = 15_000;
    private static final Logger LOG = Logger.getLogger(AppBootstrap.class.getName());

    private final Supplier<AppContext> factory;
    private volatile AppContext context;
    private volatile String failureMessage = "The application is starting.";
    private long lastAttempt;

    public AppBootstrap(Supplier<AppContext> factory) {
        this.factory = factory;
    }

    /** Attempts initialisation now (synchronised: only one thread initialises). */
    public synchronized void start() {
        if (context != null) {
            return;
        }
        lastAttempt = System.currentTimeMillis();
        try {
            context = factory.get();
            failureMessage = null;
            LOG.info("UrbanSync started successfully.");
        } catch (ConfigurationException e) {
            failureMessage = e.getMessage();
            LOG.log(Level.SEVERE, "UrbanSync could not start: " + e.getMessage());
        } catch (RuntimeException e) {
            failureMessage = "Unexpected startup error (" + e.getClass().getSimpleName() + "). See the Tomcat log.";
            LOG.log(Level.SEVERE, "UrbanSync could not start", e);
        }
    }

    /** Retries a failed start if the retry interval has passed. */
    public void retryIfDue() {
        if (context == null && System.currentTimeMillis() - lastAttempt >= RETRY_INTERVAL_MS) {
            start();
        }
    }

    public boolean isReady() {
        return context != null;
    }

    public AppContext context() {
        AppContext c = context;
        if (c == null) {
            throw new ConfigurationException(failureMessage);
        }
        return c;
    }

    public String failureMessage() {
        return failureMessage;
    }

    public synchronized void stop() {
        if (context != null) {
            context.close();
            context = null;
        }
    }
}
