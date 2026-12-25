package dev.tieredsmp.storage;

import dev.tieredsmp.config.settings.StorageSettings;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** MySQL and MariaDB. The driver is part of the Paper server. */
public final class MySqlDialect implements SqlDialect {

    private final StorageSettings.MySql settings;

    /**
     * Creates the dialect.
     *
     * @param settings the connection details
     */
    public MySqlDialect(@NotNull StorageSettings.MySql settings) {
        this.settings = settings;
    }

    @Override
    public @NotNull String driverClass() {
        return "com.mysql.cj.jdbc.Driver";
    }

    @Override
    public @NotNull Connection connect() throws SQLException {
        Properties properties = new Properties();
        properties.setProperty("user", settings.username());
        properties.setProperty("password", settings.password());
        properties.setProperty("sslMode", settings.useSsl() ? "REQUIRED" : "DISABLED");
        // Without encryption, newer MySQL versions only accept a login when the driver may ask for the server's key.
        properties.setProperty("allowPublicKeyRetrieval", String.valueOf(!settings.useSsl()));
        properties.setProperty("characterEncoding", "UTF-8");
        properties.setProperty("connectTimeout", "10000");
        properties.setProperty("socketTimeout", "30000");
        // Sends a batch of rows as one statement, which makes saving hundreds of players much faster.
        properties.setProperty("rewriteBatchedStatements", "true");
        String url = "jdbc:mysql://" + settings.host() + ":" + settings.port() + "/" + settings.database();
        return DriverManager.getConnection(url, properties);
    }

    @Override
    public @NotNull String schemaResource() {
        return "schema/mysql.sql";
    }

    @Override
    public @NotNull String upsert(@NotNull String table, @NotNull String key, @NotNull List<String> columns) {
        String placeholders = "?" + ", ?".repeat(columns.size());
        // VALUES(column) is understood by every MySQL and MariaDB version.
        String updates = columns.stream().map(column -> column + " = VALUES(" + column + ")")
                .collect(Collectors.joining(", "));
        return "INSERT INTO " + table + " (" + key + ", " + String.join(", ", columns) + ") VALUES (" + placeholders
                + ") ON DUPLICATE KEY UPDATE " + updates;
    }

    @Override
    public @NotNull String equalsIgnoreCase(@NotNull String column) {
        // The default collations of MySQL and MariaDB already ignore the case.
        return column + " = ?";
    }

    @Override
    public @NotNull String describe() {
        return "MySQL (" + settings + ")";
    }
}
