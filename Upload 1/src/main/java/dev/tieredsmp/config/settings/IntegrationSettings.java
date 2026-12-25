package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code integrations} section.
 *
 * @param placeholderApi   whether placeholders are registered
 * @param luckPerms        whether permission contexts are registered
 * @param vault            whether money rewards are paid
 * @param metrics          whether anonymous usage numbers are sent to bStats
 * @param bStatsPluginId   id of the plugin on bStats, 0 when it is not registered
 * @param updateChecker    whether the plugin looks for new versions
 * @param updateRepository GitHub repository as {@code owner/name}, empty to use the one the jar was built in
 * @param notifyAdmins     whether admins are told about new versions when they join
 */
public record IntegrationSettings(boolean placeholderApi, boolean luckPerms, boolean vault, boolean metrics,
                                  int bStatsPluginId, boolean updateChecker, @NotNull String updateRepository,
                                  boolean notifyAdmins) {

    static IntegrationSettings read(SectionReader in) {
        SectionReader metrics = in.section("metrics");
        SectionReader updates = in.section("update-checker");
        String repository = updates.text("repository").trim();
        if (!repository.isEmpty() && !repository.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
            updates.report("repository", repository, "\"owner/name\" or an empty text");
            repository = "";
        }
        return new IntegrationSettings(in.flag("placeholderapi"), in.flag("luckperms"), in.flag("vault"),
                metrics.flag("enabled"), metrics.integer("bstats-plugin-id", 0, Integer.MAX_VALUE),
                updates.flag("enabled"), repository, updates.flag("notify-admins"));
    }
}
