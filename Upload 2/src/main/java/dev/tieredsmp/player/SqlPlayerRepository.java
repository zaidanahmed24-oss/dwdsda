package dev.tieredsmp.player;

import dev.tieredsmp.storage.DatabaseManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;

/** Stores player data in the {@code players} table. */
public final class SqlPlayerRepository implements PlayerRepository {

    /** All columns except the key, in the order used by {@link #bind}. */
    private static final List<String> COLUMNS = List.of("name", "player_rank", "playtime_millis", "kills", "deaths",
            "total_swaps", "ranks_stolen", "ranks_lost", "best_rank", "last_rank_change", "preferences", "first_seen",
            "last_seen");

    private final DatabaseManager database;
    private final String table;
    private final String select;
    private final String selectByName;
    private final String upsert;

    /**
     * Creates the repository.
     *
     * @param database runs the statements
     */
    public SqlPlayerRepository(@NotNull DatabaseManager database) {
        this.database = database;
        this.table = database.table("players");
        this.select = "SELECT uuid, " + String.join(", ", COLUMNS) + " FROM " + table;
        // Names can move to another account. The account that was here last is the right one.
        this.selectByName = select + " WHERE " + database.dialect().equalsIgnoreCase("name")
                + " ORDER BY last_seen DESC LIMIT 1";
        this.upsert = database.dialect().upsert(table, "uuid", COLUMNS);
    }

    @Override
    public @NotNull CompletableFuture<Optional<PlayerRecord>> find(@NotNull UUID uniqueId) {
        return database.read("load player " + uniqueId, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(select + " WHERE uuid = ?")) {
                statement.setString(1, uniqueId.toString());
                return first(statement);
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Optional<PlayerRecord>> findByName(@NotNull String name) {
        return database.read("find player " + name, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(selectByName)) {
                statement.setString(1, name);
                return first(statement);
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<List<PlayerRecord>> findRanked() {
        return database.read("load ranked players", connection -> {
            String sql = select + " WHERE player_rank IS NOT NULL ORDER BY player_rank, last_rank_change DESC";
            try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
                List<PlayerRecord> result = new ArrayList<>();
                while (rows.next()) {
                    result.add(read(rows));
                }
                return result;
            }
        });
    }

    @Override
    public @NotNull CompletableFuture<Void> save(@NotNull Collection<PlayerRecord> players) {
        if (players.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        List<PlayerRecord> rows = List.copyOf(players);
        return database.write("save " + rows.size() + " players", connection -> upsertAll(connection, rows));
    }

    @Override
    public @NotNull CompletableFuture<Void> replaceRanks(@NotNull Collection<PlayerRecord> players) {
        List<PlayerRecord> rows = List.copyOf(players);
        return database.write("replace all ranks", connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("UPDATE " + table + " SET player_rank = NULL WHERE player_rank IS NOT NULL");
            }
            upsertAll(connection, rows);
        });
    }

    private void upsertAll(Connection connection, List<PlayerRecord> rows) throws SQLException {
        if (rows.isEmpty()) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement(upsert)) {
            for (PlayerRecord row : rows) {
                bind(statement, row);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void bind(PreparedStatement statement, PlayerRecord row) throws SQLException {
        statement.setString(1, row.uniqueId().toString());
        statement.setString(2, row.name());
        setRank(statement, 3, row.rank());
        statement.setLong(4, row.playtimeMillis());
        statement.setInt(5, row.kills());
        statement.setInt(6, row.deaths());
        statement.setInt(7, row.totalSwaps());
        statement.setInt(8, row.ranksStolen());
        statement.setInt(9, row.ranksLost());
        setRank(statement, 10, row.bestRank());
        statement.setLong(11, row.lastRankChange());
        statement.setInt(12, row.preferences());
        statement.setLong(13, row.firstSeen());
        statement.setLong(14, row.lastSeen());
    }

    private static void setRank(PreparedStatement statement, int index, int rank) throws SQLException {
        if (rank == 0) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, rank);
        }
    }

    private static Optional<PlayerRecord> first(PreparedStatement statement) throws SQLException {
        try (ResultSet rows = statement.executeQuery()) {
            return rows.next() ? Optional.of(read(rows)) : Optional.empty();
        }
    }

    /** {@link ResultSet#getInt} returns 0 for NULL, which is exactly how "no rank" is represented. */
    private static PlayerRecord read(ResultSet row) throws SQLException {
        return new PlayerRecord(UUID.fromString(row.getString("uuid")), row.getString("name"),
                row.getInt("player_rank"), row.getLong("playtime_millis"), row.getInt("kills"), row.getInt("deaths"),
                row.getInt("total_swaps"), row.getInt("ranks_stolen"), row.getInt("ranks_lost"),
                row.getInt("best_rank"), row.getLong("last_rank_change"), row.getInt("preferences"),
                row.getLong("first_seen"), row.getLong("last_seen"));
    }
}
