package dev.tieredsmp.message;

import org.jetbrains.annotations.NotNull;

/** Every text the plugin can send. Each constant points to an entry of the {@code messages} section. */
public enum Message {

    NO_PERMISSION("general.no-permission"),
    PLAYERS_ONLY("general.players-only"),
    PLAYER_NOT_FOUND("general.player-not-found"),
    PLAYER_NOT_ONLINE("general.player-not-online"),
    USAGE("general.usage"),
    UNKNOWN_COMMAND("general.unknown-command"),
    INVALID_RANK("general.invalid-rank"),
    DATA_LOADING("general.data-loading"),
    STORAGE_ERROR("general.storage-error"),
    RELOADING("general.reloading"),
    RELOADED("general.reloaded"),
    RELOAD_FAILED("general.reload-failed"),
    RESTART_NEEDED("general.restart-needed"),
    SETTING_SAVED("general.setting-saved"),
    UPDATE_AVAILABLE("general.update-available"),

    LABEL_UNRANKED("labels.unranked"),
    LABEL_HIDDEN_RANK("labels.hidden-rank"),
    LABEL_NO_TIER("labels.no-tier"),
    LABEL_ONLINE("labels.online"),
    LABEL_OFFLINE("labels.offline"),
    LABEL_ENABLED("labels.enabled"),
    LABEL_DISABLED("labels.disabled"),
    LABEL_NEVER("labels.never"),
    LABEL_AGO("labels.ago"),
    LABEL_DAYS("labels.days"),
    LABEL_HOURS("labels.hours"),
    LABEL_MINUTES("labels.minutes"),
    LABEL_SECONDS("labels.seconds"),

    SEASON_STARTED("season.started"),
    SEASON_ALREADY_RUNNING("season.already-running"),
    SEASON_STILL_SPINNING("season.still-spinning"),
    SEASON_NOBODY_ONLINE("season.nobody-online"),
    SEASON_REROLLING("season.rerolling"),
    SEASON_REROLLING_ONE("season.rerolling-one"),
    SEASON_RANDOMIZED("season.randomized"),
    SEASON_RESET_CONFIRM("season.reset-confirm"),
    SEASON_RESET("season.reset"),
    SEASON_OUT_OF_RANKS("season.out-of-ranks"),
    SEASON_LATE_JOIN("season.late-join"),
    SEASON_ANNOUNCE("season.announce"),
    SEASON_SUMMARY_HEADER("season.summary-header"),
    SEASON_SUMMARY_ENTRY("season.summary-entry"),
    SEASON_SUMMARY_FOOTER("season.summary-footer"),

    RANK_NOW("rank.now"),
    RANK_NOW_UNRANKED("rank.now-unranked"),
    RANK_SET("rank.set"),
    RANK_SET_WITH_SWAP("rank.set-with-swap"),
    RANK_ALREADY_HAS("rank.already-has"),
    RANK_REMOVED("rank.removed"),
    RANK_HAS_NONE("rank.has-none"),
    RANK_SWAPPED("rank.swapped"),
    RANK_SWAP_SAME("rank.swap-same"),
    RANK_SWAP_NOTHING("rank.swap-nothing"),
    RANK_BEST_ALREADY("rank.best-already"),
    RANK_WORST_ALREADY("rank.worst-already"),
    RANK_NO_FREE("rank.no-free-rank"),
    RANK_BONUS_APPLIED("rank.bonus-applied"),
    RANK_BONUS_GRANTED("rank.bonus-granted"),
    RANK_BONUS_CLEARED("rank.bonus-cleared"),

    SWAP_BROADCAST("swap.broadcast"),
    SWAP_BROADCAST_DOWNGRADE("swap.broadcast-downgrade"),
    SWAP_VICTIM("swap.victim"),

    EINV_NO_RANK("einv.no-rank"),
    EINV_NO_RANK_STORED("einv.no-rank-stored"),
    EINV_DISABLED("einv.disabled"),
    EINV_LOAD_FAILED("einv.load-failed"),
    EINV_CHANGED("einv.changed"),
    EINV_VIEWING_EMPTY("einv.viewing-empty"),

    PLAYTIME_OWN("playtime.own"),
    PLAYTIME_OTHER("playtime.other"),

    INFO("info"),

    LIST_HEADER("list.header"),
    LIST_ENTRY("list.entry"),
    LIST_EMPTY("list.empty"),
    LIST_FOOTER("list.footer"),

    HELP_HEADER("help.header"),
    HELP_ENTRY("help.entry"),

    DEBUG_ENABLED("debug.enabled"),
    DEBUG_DISABLED("debug.disabled"),
    DEBUG_PREVIEW("debug.preview"),
    DEBUG_REPORT("debug.report"),

    MACHINE_INTRO_TITLE("machine.intro-title"),
    MACHINE_INTRO_SUBTITLE("machine.intro-subtitle"),
    MACHINE_COUNTDOWN_TITLE("machine.countdown-title"),
    MACHINE_COUNTDOWN_SUBTITLE("machine.countdown-subtitle"),
    MACHINE_BAR_INTRO("machine.boss-bar-intro"),
    MACHINE_BAR_WAITING("machine.boss-bar-waiting"),
    MACHINE_BAR_SPINNING("machine.boss-bar-spinning"),
    MACHINE_BAR_SUSPENSE("machine.boss-bar-suspense"),
    MACHINE_BAR_HOT("machine.boss-bar-hot"),
    MACHINE_BAR_COLD("machine.boss-bar-cold"),
    MACHINE_BAR_RESULT("machine.boss-bar-result"),
    MACHINE_BAR_FINALE("machine.boss-bar-finale"),
    MACHINE_ACTION_RANGE("machine.action-bar-range"),
    MACHINE_ACTION_WAITING("machine.action-bar-waiting"),
    MACHINE_HUD_SUBTITLE("machine.hud-subtitle"),
    MACHINE_RESULT_TITLE("machine.result-title"),
    MACHINE_RESULT_SUBTITLE("machine.result-subtitle"),
    MACHINE_RESULT_TITLE_VANILLA("machine.result-title-vanilla"),
    MACHINE_RESULT_SUBTITLE_VANILLA("machine.result-subtitle-vanilla"),

    SWAP_TITLE_STOLEN("swap-title.stolen-subtitle"),
    SWAP_TITLE_TRADED("swap-title.traded-subtitle"),
    SWAP_TITLE_LOST("swap-title.lost-subtitle");

    private final String path;

    Message(String path) {
        this.path = path;
    }

    /**
     * Returns where the text is stored.
     *
     * @return the path inside the {@code messages} section
     */
    public @NotNull String path() {
        return path;
    }
}
