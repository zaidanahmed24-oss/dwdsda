package dev.tieredsmp.util;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

/** The plugin's logger with a debug level that can be switched on in game. */
public final class PluginLog {

    private final Logger logger;
    private final AtomicInteger errors = new AtomicInteger();
    private volatile boolean debug;

    /**
     * Creates the logger.
     *
     * @param logger the logger of the plugin
     */
    public PluginLog(@NotNull Logger logger) {
        this.logger = logger;
    }

    /**
     * Switches detailed logging on or off.
     *
     * @param enabled whether {@link #debug(Supplier)} prints anything
     */
    public void setDebug(boolean enabled) {
        this.debug = enabled;
    }

    /**
     * Checks whether detailed logging is on.
     *
     * @return {@code true} if it is on
     */
    public boolean isDebug() {
        return debug;
    }

    /**
     * Logs a detail that is only interesting while searching for a problem.
     *
     * @param message creates the text, only called while detailed logging is on
     */
    public void debug(@NotNull Supplier<String> message) {
        if (debug) {
            logger.info("[debug] {}", message.get());
        }
    }

    /**
     * Logs normal information.
     *
     * @param message the text
     */
    public void info(@NotNull String message) {
        logger.info(message);
    }

    /**
     * Logs something the admin should look at.
     *
     * @param message the text
     */
    public void warn(@NotNull String message) {
        logger.warn(message);
    }

    /**
     * Logs a problem whose cause is clear from the message, so nobody has to read a stack trace.
     *
     * @param message what happened and how to fix it
     */
    public void error(@NotNull String message) {
        errors.incrementAndGet();
        logger.error(message);
    }

    /**
     * Logs an error.
     *
     * @param message what went wrong and what happens now
     * @param cause   the exception
     */
    public void error(@NotNull String message, @NotNull Throwable cause) {
        errors.incrementAndGet();
        logger.error(message, cause);
    }

    /**
     * Counts the errors since the plugin started.
     *
     * @return the number of errors, 0 if everything is fine
     */
    public int errorCount() {
        return errors.get();
    }
}
