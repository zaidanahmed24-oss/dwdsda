package dev.tieredsmp.gui;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;

/** The placeholders that describe one player, used by menus and by {@code /tieredsmp info}. */
public final class ProfileTags {

    private ProfileTags() {
    }

    /**
     * Collects everything that is known about a player.
     *
     * @param services the services of the plugin
     * @param profile  the player
     * @return the placeholders
     */
    public static @NotNull TagResolver of(@NotNull PluginServices services, @NotNull PlayerProfile profile) {
        int rank = profile.visibleRank();
        return TagResolver.resolver(
                services.formatter().tags(rank),
                services.formatter().tags(services.bonuses().of(profile)),
                Tags.text("player", profile.name()),
                Tags.component("status", services.messages().get(profile.isOnline() ? Message.LABEL_ONLINE
                        : Message.LABEL_OFFLINE)),
                // The best rank may be the one the slot machine has not shown yet.
                Tags.component("best_rank", services.formatter().rank(profile.isRankHidden() ? 0
                        : profile.bestRank())),
                Tags.text("playtime", services.playtime().format(services.playtime().total(profile))),
                Tags.text("kills", profile.kills()),
                Tags.text("deaths", profile.deaths()),
                Tags.text("swaps", profile.totalSwaps()),
                Tags.text("stolen", profile.ranksStolen()),
                Tags.text("lost", profile.ranksLost()),
                Tags.text("last_change", services.playtime().formatAgo(profile.lastRankChange())));
    }
}
