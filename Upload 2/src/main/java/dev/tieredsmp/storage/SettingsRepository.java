package dev.tieredsmp.storage;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Stores the state of the plugin itself, such as the current season, as simple pairs of name and value. */
public final class SettingsRepository {

    private final DatabaseManager database;
    private final String table;
    private final String upsert;

    /**
     * Creates the repository.
     *
     * @param database runs the statements
     */
    public SettingsRepository(@NotNull DatabaseManager database) {
        this.database = database;
        this.table = database.table("settings");
        this.upsert = database.dialect().upsert(table, "setting_key", List.of("setting_value"));
    }

    /**
     * Loads all values.
     *
     * @return the values by name
     */
    public @NotNull CompletableFuture<Map<String, String>> loadAll() {
        return database.read("load settings", connection -> {
            Map<String, String> values = new HashMap<>();
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery("SELECT setting_key, setting_value FROM " + table)) {
                while (rows.next()) {
                    values.put(rows.getString("setting_key"), rows.getString("setting_value"));
                }
            }
            return values;
        });
    }

    /**
     * Stores values. Values with other names are not touched.
     *
     * @param values the values by name
     * @return completes when the values are stored
     */
    public @NotNull CompletableFuture<Void> save(@NotNull Map<String, String> values) {
        Map<String, String> copy = Map.copyOf(values);
        return database.write("save settings", connection -> {
            try (PreparedStatement statement = connection.prepareStatement(upsert)) {
                for (Map.Entry<String, String> entry : copy.entrySet()) {
                    statement.setString(1, entry.getKey());
                    statement.setString(2, entry.getValue());
                    statement.addBatch();
                }
                statement.executeBatch();
            }
        });
    }
}
