package dev.tieredsmp.storage;

import dev.tieredsmp.util.PluginLog;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Runs every database access on one background thread with one connection.
 *
 * <p>One thread is a deliberate choice. All tasks run strictly in the order they were submitted, so a player who leaves
 * and joins again within the same second always reads what was just saved. The work itself is tiny: a few hundred rows
 * per minute, written as one batch. A connection pool would add nothing but the chance of tasks overtaking each other.
 */
public final class DatabaseManager implements AutoCloseable {

    /** A connection that was idle for longer than this is checked before it is used again. */
    private static final long VALIDATE_AFTER_NANOS = TimeUnit.SECONDS.toNanos(30);

    private static final int VALIDATE_TIMEOUT_SECONDS = 3;

    private final SqlDialect dialect;
    private final String tablePrefix;
    private final PluginLog log;
    private final ThreadPoolExecutor executor;

    /** Only used by the database thread. */
    private @Nullable Connection connection;
    private long lastUse;

    private volatile double lastWriteMillis;

    /**
     * Creates the manager. Nothing is opened before {@link #open()}.
     *
     * @param dialect     the kind of database
     * @param tablePrefix text in front of every table name
     * @param log         the logger
     */
    public DatabaseManager(@NotNull SqlDialect dialect, @NotNull String tablePrefix, @NotNull PluginLog log) {
        this.dialect = dialect;
        this.tablePrefix = tablePrefix;
        this.log = log;
        this.executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), task -> {
            Thread thread = new Thread(task, "TieredSMP Database");
            thread.setDaemon(false);
            return thread;
        });
    }

    /**
     * Database work that returns a result.
     *
     * @param <T> type of the result
     */
    @FunctionalInterface
    public interface Query<T> {

        /**
         * Runs the work.
         *
         * @param connection an open connection inside a transaction
         * @return the result
         * @throws SQLException if the database reports an error
         */
        T run(@NotNull Connection connection) throws SQLException;
    }

    /** Database work without a result. */
    @FunctionalInterface
    public interface Update {

        /**
         * Runs the work.
         *
         * @param connection an open connection inside a transaction
         * @throws SQLException if the database reports an error
         */
        void run(@NotNull Connection connection) throws SQLException;
    }

    /**
     * Connects and creates missing tables.
     *
     * @return completes when the database is ready
     */
    public @NotNull CompletableFuture<Void> open() {
        try {
            Class.forName(dialect.driverClass());
        } catch (ClassNotFoundException missing) {
            return CompletableFuture.failedFuture(missing);
        }
        String script = readResource(dialect.schemaResource());
        return write("create tables", connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String sql : SqlScript.statements(script, tablePrefix)) {
                    statement.execute(sql);
                }
            }
        });
    }

    /**
     * Runs a query in the background.
     *
     * @param description what is done, for the log
     * @param query       the work
     * @param <T>         type of the result
     * @return the result. It completes on the database thread, so game code must switch to the main thread itself.
     */
    public <T> @NotNull CompletableFuture<T> read(@NotNull String description, @NotNull Query<T> query) {
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    result.complete(runInTransaction(query));
                } catch (SQLException | RuntimeException failed) {
                    log.error("Database task failed: " + description, failed);
                    result.completeExceptionally(failed);
                }
            });
        } catch (RejectedExecutionException closed) {
            result.completeExceptionally(closed);
        }
        return result;
    }

    /**
     * Runs a change in the background. All statements of the change take effect together or not at all.
     *
     * @param description what is done, for the log
     * @param update      the work. It may run twice if the connection breaks, so it must be repeatable.
     * @return completes when the change is stored
     */
    public @NotNull CompletableFuture<Void> write(@NotNull String description, @NotNull Update update) {
        return read(description, connection -> {
            long start = System.nanoTime();
            update.run(connection);
            lastWriteMillis = (System.nanoTime() - start) / 1_000_000.0;
            log.debug(() -> "Database: " + description + " took " + Math.round(lastWriteMillis * 100) / 100.0 + " ms");
            return null;
        });
    }

    /**
     * Returns the full name of a table.
     *
     * @param name the name without prefix
     * @return the name with the configured prefix
     */
    public @NotNull String table(@NotNull String name) {
        return tablePrefix + name;
    }

    /**
     * Returns the kind of database.
     *
     * @return the dialect
     */
    public @NotNull SqlDialect dialect() {
        return dialect;
    }

    /**
     * Returns the number of tasks that wait for the database.
     *
     * @return the length of the queue
     */
    public int queuedTasks() {
        return executor.getQueue().size();
    }

    /**
     * Returns the duration of the last write.
     *
     * @return the time in milliseconds
     */
    public double lastWriteMillis() {
        return lastWriteMillis;
    }

    /** Finishes all waiting tasks and closes the connection. Only called while the plugin is stopping. */
    @Override
    public void close() {
        if (executor.isShutdown()) {
            return;
        }
        executor.execute(this::closeConnection);
        executor.shutdown();
        try {
            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                log.warn("The database did not finish within 30 seconds. Some of the last changes may be lost.");
                executor.shutdownNow();
            }
        } catch (InterruptedException interrupted) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private <T> T runInTransaction(Query<T> query) throws SQLException {
        try {
            return attempt(query);
        } catch (SQLException failed) {
            if (isUsable()) {
                throw failed;
            }
            // The connection was lost, for example because the MySQL server restarted. Try once more.
            log.debug(() -> "Database connection lost, connecting again: " + failed.getMessage());
            closeConnection();
            return attempt(query);
        }
    }

    private <T> T attempt(Query<T> query) throws SQLException {
        Connection active = activeConnection();
        active.setAutoCommit(false);
        try {
            T result = query.run(active);
            active.commit();
            return result;
        } catch (SQLException | RuntimeException failed) {
            try {
                active.rollback();
            } catch (SQLException rollbackFailed) {
                failed.addSuppressed(rollbackFailed);
            }
            throw failed;
        } finally {
            lastUse = System.nanoTime();
        }
    }

    private Connection activeConnection() throws SQLException {
        if (connection != null && System.nanoTime() - lastUse > VALIDATE_AFTER_NANOS && !isUsable()) {
            closeConnection();
        }
        if (connection == null) {
            connection = dialect.connect();
        }
        return connection;
    }

    private boolean isUsable() {
        try {
            return connection != null && connection.isValid(VALIDATE_TIMEOUT_SECONDS);
        } catch (SQLException broken) {
            return false;
        }
    }

    private void closeConnection() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            log.debug(() -> "Closing the database connection failed: " + ignored.getMessage());
        } finally {
            connection = null;
        }
    }

    private String readResource(String path) {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException(path + " is missing in the plugin jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException failed) {
            throw new CompletionException(failed);
        }
    }
}
