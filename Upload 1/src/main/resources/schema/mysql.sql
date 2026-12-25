-- TieredSMP schema for MySQL and MariaDB.
-- {prefix} is replaced with storage.table-prefix from config.yml before the statements run.

-- One row per player who has ever joined.
CREATE TABLE IF NOT EXISTS {prefix}players (
    uuid             CHAR(36)    NOT NULL PRIMARY KEY,
    name             VARCHAR(32) NOT NULL,
    player_rank      INT         NULL,                 -- 1 to max-rank, NULL means no rank
    playtime_millis  BIGINT      NOT NULL DEFAULT 0,
    kills            INT         NOT NULL DEFAULT 0,
    deaths           INT         NOT NULL DEFAULT 0,
    total_swaps      INT         NOT NULL DEFAULT 0,
    ranks_stolen     INT         NOT NULL DEFAULT 0,
    ranks_lost       INT         NOT NULL DEFAULT 0,
    best_rank        INT         NULL,                 -- best rank ever held, NULL if never ranked
    last_rank_change BIGINT      NOT NULL DEFAULT 0,   -- epoch milliseconds, 0 means never
    preferences      INT         NOT NULL DEFAULT 15,  -- bit set of the player's personal settings
    first_seen       BIGINT      NOT NULL DEFAULT 0,   -- epoch milliseconds
    last_seen        BIGINT      NOT NULL DEFAULT 0,   -- epoch milliseconds
    INDEX {prefix}players_rank (player_rank),
    INDEX {prefix}players_name (name)
) DEFAULT CHARACTER SET utf8mb4;

-- Extra inventories (/einv). All 54 slots are stored, including the locked ones.
CREATE TABLE IF NOT EXISTS {prefix}inventories (
    uuid       CHAR(36) NOT NULL PRIMARY KEY,
    contents   LONGBLOB NOT NULL,                      -- Paper item bytes, upgraded by the server on load
    updated_at BIGINT   NOT NULL
) DEFAULT CHARACTER SET utf8mb4;

-- Plugin state such as the current season and the schema version.
CREATE TABLE IF NOT EXISTS {prefix}settings (
    setting_key   VARCHAR(64)  NOT NULL PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL
) DEFAULT CHARACTER SET utf8mb4;
