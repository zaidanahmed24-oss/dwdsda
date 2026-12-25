package dev.tieredsmp.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** SQLite: a single file in the plugin folder. The driver is part of the Paper server. */
public final class SqliteDialect implements SqlDialect {

    private final Path file;

    /**
     * Creates the dialect.
     *
     * @param file the database file
     */
    public SqliteDialect(@NotNull Path file) {
        this.file = file;
    }

    @Override
    public @NotNull String driverClass() {
        return "org.sqlite.JDBC";
    }

    @Override
    public @NotNull Connection connect() throws SQLException {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
        } catch (IOException failed) {
            throw new SQLException("The folder of the database could not be created", failed);
        }
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            // Write-ahead logging: a crash in the middle of a write cannot damage the file.
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("PRAGMA synchronous = NORMAL");
            statement.execute("PRAGMA busy_timeout = 5000");
            return connection;
        } catch (SQLException failed) {
            connection.close();
            throw failed;
        }
    }

    @Override
    public @NotNull String schemaResource() {
        return "schema/sqlite.sql";
    }

    @Override
    public @NotNull String upsert(@NotNull String table, @NotNull String key, @NotNull List<String> columns) {
        String placeholders = "?" + ", ?".repeat(columns.size());
        String updates = columns.stream().map(column -> column + " = excluded." + column)
                .collect(Collectors.joining(", "));
        return "INSERT INTO " + table + " (" + key + ", " + String.join(", ", columns) + ") VALUES (" + placeholders
                + ") ON CONFLICT(" + key + ") DO UPDATE SET " + updates;
    }

    @Override
    public @NotNull String equalsIgnoreCase(@NotNull String column) {
        return column + " = ? COLLATE NOCASE";
    }

    @Override
    public @NotNull String describe() {
        return "SQLite (" + file.getFileName() + ")";
    }
}
