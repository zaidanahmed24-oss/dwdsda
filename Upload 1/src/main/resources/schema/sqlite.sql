-- TieredSMP schema for SQLite.
-- {prefix} is replaced with storage.table-prefix from config.yml before the statements run.

-- One row per player who has ever joined.
CREATE TABLE IF NOT EXISTS {prefix}players (
    uuid             TEXT    NOT NULL PRIMARY KEY,
    name             TEXT    NOT NULL,
    player_rank      INTEGER,                      -- 1 to max-rank, NULL means no rank
    playtime_millis  INTEGER NOT NULL DEFAULT 0,
    kills            INTEGER NOT NULL DEFAULT 0,
    deaths           INTEGER NOT NULL DEFAULT 0,
    total_swaps      INTEGER NOT NULL DEFAULT 0,
    ranks_stolen     INTEGER NOT NULL DEFAULT 0,
    ranks_lost       INTEGER NOT NULL DEFAULT 0,
    best_rank        INTEGER,                      -- best rank ever held, NULL if never ranked
    last_rank_change INTEGER NOT NULL DEFAULT 0,   -- epoch milliseconds, 0 means never
    preferences      INTEGER NOT NULL DEFAULT 15,  -- bit set of the player's personal settings
    first_seen       INTEGER NOT NULL DEFAULT 0,   -- epoch milliseconds
    last_seen        INTEGER NOT NULL DEFAULT 0    -- epoch milliseconds
);

CREATE INDEX IF NOT EXISTS {prefix}players_rank ON {prefix}players (player_rank);
CREATE INDEX IF NOT EXISTS {prefix}players_name ON {prefix}players (name COLLATE NOCASE);

-- Extra inventories (/einv). All 54 slots are stored, including the locked ones.
CREATE TABLE IF NOT EXISTS {prefix}inventories (
    uuid       TEXT    NOT NULL PRIMARY KEY,
    contents   BLOB    NOT NULL,                   -- Paper item bytes, upgraded by the server on load
    updated_at INTEGER NOT NULL
);

-- Plugin state such as the current season and the schema version.
CREATE TABLE IF NOT EXISTS {prefix}settings (
    setting_key   TEXT NOT NULL PRIMARY KEY,
    setting_value TEXT NOT NULL
);
