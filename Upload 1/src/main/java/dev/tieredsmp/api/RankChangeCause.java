package dev.tieredsmp.api;

/** Why a player's rank changed. */
public enum RankChangeCause {
    /** A new season started. */
    SEASON_START,
    /** Ranks were rolled again. */
    REROLL,
    /** A player killed another player. */
    KILL,
    /** An admin changed the rank with a command or a menu. */
    ADMIN,
    /** The player joined during a season and got a rank without bonuses. */
    LATE_JOIN,
    /** All ranks were removed. */
    RESET
}
