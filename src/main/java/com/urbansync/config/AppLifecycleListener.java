package com.urbansync.config;

import com.urbansync.exception.ConfigurationException;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.SessionCookieConfig;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Starts and stops the application with the web context (declared in web.xml).
 *
 * <p>On start: reads configuration, configures the session cookie (HttpOnly, SameSite=Lax,
 * Secure in production), and initialises the {@link AppContext}. On stop: shuts down the
 * simulation thread pool, closes the connection pool and deregisters the JDBC driver to
 * avoid class-loader leaks on redeploy.</p>
 */
public class AppLifecycleListener implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppLifecycleListener.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext servletContext = event.getServletContext();
        AppConfig config = null;
        try {
            config = AppConfig.load();
            LOG.info("UrbanSync configuration: " + config.describe());
        } catch (ConfigurationException e) {
            LOG.severe("UrbanSync configuration error: " + e.getMessage());
        }

        SessionCookieConfig cookie = servletContext.getSessionCookieConfig();
        cookie.setHttpOnly(true);
        cookie.setSecure(config != null && config.secureCookies());
        cookie.setAttribute("SameSite", "Lax");

        final AppConfig loaded = config;
        AppBootstrap bootstrap = new AppBootstrap(() -> {
            AppConfig cfg = loaded != null ? loaded : AppConfig.load(); // re-reads so the error is reported again
            return AppContext.create(cfg);
        });
        servletContext.setAttribute(AppBootstrap.ATTRIBUTE, bootstrap);
        bootstrap.start();
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        Object attribute = event.getServletContext().getAttribute(AppBootstrap.ATTRIBUTE);
        if (attribute instanceof AppBootstrap bootstrap) {
            bootstrap.stop();
        }
        deregisterDrivers();
        stopMySqlCleanupThread();
    }

    private static void deregisterDrivers() {
        ClassLoader webappLoader = Thread.currentThread().getContextClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == webappLoader) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException e) {
                    LOG.log(Level.WARNING, "Could not deregister JDBC driver", e);
                }
            }
        }
    }

    /** Stops MySQL Connector/J's background thread (called reflectively: no compile-time dependency). */
    private static void stopMySqlCleanupThread() {
        try {
            Class.forName("com.mysql.cj.jdbc.AbandonedConnectionCleanupThread")
                    .getMethod("checkedShutdown").invoke(null);
        } catch (ClassNotFoundException e) {
            // driver not present — nothing to stop
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOG.log(Level.FINE, "Could not stop MySQL cleanup thread", e);
        }
    }
}
