package dev.tieredsmp.storage;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** The differences between the supported databases. Everything else is plain SQL that works in both. */
public interface SqlDialect {

    /**
     * Returns the JDBC driver. Drivers inside a server jar are not always found by themselves, so it is loaded by name.
     *
     * @return the full class name
     */
    @NotNull String driverClass();

    /**
     * Opens a connection that is ready to use.
     *
     * @return the connection
     * @throws SQLException if the database cannot be reached
     */
    @NotNull Connection connect() throws SQLException;

    /**
     * Returns the file with the {@code CREATE TABLE} statements.
     *
     * @return the path inside the jar
     */
    @NotNull String schemaResource();

    /**
     * Creates a statement that inserts a row or updates the existing row with the same key.
     *
     * @param table   the table
     * @param key     the primary key column
     * @param columns the other columns
     * @return the statement with one {@code ?} for the key, followed by one for every other column
     */
    @NotNull String upsert(@NotNull String table, @NotNull String key, @NotNull List<String> columns);

    /**
     * Creates a comparison that ignores upper and lower case and can use the index of the column.
     *
     * @param column the column
     * @return the condition with one {@code ?}
     */
    @NotNull String equalsIgnoreCase(@NotNull String column);

    /**
     * Returns a readable name for status messages. It never contains a password.
     *
     * @return for example {@code SQLite (data.db)}
     */
    @NotNull String describe();
}
