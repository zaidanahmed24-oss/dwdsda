package dev.tieredsmp.integration;

import dev.tieredsmp.bonus.BonusManager;
import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.playtime.PlaytimeManager;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankManager;
import dev.tieredsmp.rank.RankTier;
import dev.tieredsmp.season.SeasonManager;
import dev.tieredsmp.util.Numbers;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Calculates the values of all placeholders. It knows nothing about PlaceholderAPI, so it can be used and tested
 * without that plugin.
 */
public final class PlaceholderResolver {

    private static final Pattern TOP = Pattern.compile("top_(\\d{1,5})(?:_(name|playtime|kills|tier))?");
    private static final String NOTHING = "-";

    /** Many plugins only understand the old colour codes, in this unusual but widely supported form. */
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('§')
            .hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private final ConfigManager config;
    private final ProfileManager profiles;
    private final RankManager ranks;
    private final RankFormatter formatter;
    private final BonusManager bonuses;
    private final PlaytimeManager playtime;
    private final SeasonManager season;

    /**
     * Creates the resolver.
     *
     * @param config    the settings
     * @param profiles  player data
     * @param ranks     knows who holds which rank
     * @param formatter writes ranks
     * @param bonuses   knows the bonuses
     * @param playtime  calculates playtime
     * @param season    knows the season
     */
    public PlaceholderResolver(@NotNull ConfigManager config, @NotNull ProfileManager profiles,
                               @NotNull RankManager ranks, @NotNull RankFormatter formatter,
                               @NotNull BonusManager bonuses, @NotNull PlaytimeManager playtime,
                               @NotNull SeasonManager season) {
        this.config = config;
        this.profiles = profiles;
        this.ranks = ranks;
        this.formatter = formatter;
        this.bonuses = bonuses;
        this.playtime = playtime;
        this.season = season;
    }

    /**
     * Calculates a placeholder.
     *
     * @param player the player it is about, or {@code null} for general placeholders
     * @param name   the name without {@code %tieredsmp_} and {@code %}
     * @return the value, or {@code null} if there is no such placeholder
     */
    public @Nullable String resolve(@Nullable UUID player, @NotNull String name) {
        switch (name) {
            case "season" -> {
                return Integer.toString(season.number());
            }
            case "season_running" -> {
                return yesNo(season.isRunning());
            }
            case "ranked_players" -> {
                return Integer.toString(ranks.rankedCount());
            }
            default -> {
                Matcher top = TOP.matcher(name);
                if (top.matches()) {
                    return resolveTop(Integer.parseInt(top.group(1)), top.group(2));
                }
            }
        }
        PlayerProfile profile = player == null ? null : profiles.cached(player).orElse(null);
        return profile == null ? "" : resolvePlayer(profile, name);
    }

    private @Nullable String resolvePlayer(PlayerProfile profile, String name) {
        int rank = profile.visibleRank();
        RankTier tier = formatter.tier(rank);
        RankBonus bonus = bonuses.of(profile);
        return switch (name) {
            case "rank" -> rank == 0 ? NOTHING : Integer.toString(rank);
            case "rank_colored" -> legacy(formatter.rank(rank));
            case "rank_minimessage" -> MiniMessage.miniMessage().serialize(formatter.rank(rank));
            case "tier" -> tier == null ? NOTHING : tier.id();
            case "tier_colored" -> legacy(formatter.tierName(rank));
            case "tier_minimessage" -> MiniMessage.miniMessage().serialize(formatter.tierName(rank));
            case "special" -> yesNo(config.current().ranks().isSpecial(rank));
            case "hearts" -> Numbers.trim(bonus.hearts());
            case "potion" -> RankFormatter.potion(bonus);
            case "xp" -> RankFormatter.experience(bonus);
            case "slots" -> Integer.toString(bonus.inventorySlots());
            case "kills" -> Integer.toString(profile.kills());
            case "deaths" -> Integer.toString(profile.deaths());
            case "swaps" -> Integer.toString(profile.totalSwaps());
            case "stolen" -> Integer.toString(profile.ranksStolen());
            case "lost" -> Integer.toString(profile.ranksLost());
            case "best_rank" -> profile.bestRank() == 0 || profile.isRankHidden() ? NOTHING
                    : Integer.toString(profile.bestRank());
            case "playtime" -> playtime.format(playtime.total(profile));
            case "playtime_hours" -> Long.toString(playtime.total(profile).toHours());
            default -> null;
        };
    }

    private String resolveTop(int rank, @Nullable String field) {
        PlayerProfile holder = ranks.holder(rank).filter(profile -> !profile.isRankHidden()).orElse(null);
        if (holder == null) {
            return NOTHING;
        }
        return switch (field == null ? "name" : field) {
            case "playtime" -> playtime.format(playtime.total(holder));
            case "kills" -> Integer.toString(holder.kills());
            case "tier" -> legacy(formatter.tierName(rank));
            default -> holder.name();
        };
    }

    private static String legacy(Component component) {
        return LEGACY.serialize(component);
    }

    private static String yesNo(boolean value) {
        return value ? "yes" : "no";
    }
}
