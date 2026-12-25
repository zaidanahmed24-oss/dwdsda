package dev.tieredsmp.rank;

import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.util.Numbers;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Writes ranks, tiers and bonuses the way they are configured. */
public final class RankFormatter {

    private final ConfigManager config;
    private final MessageService messages;

    /** Formatted ranks. Gradients are slow to calculate and the same few ranks are needed all the time. */
    private final Map<Integer, Component> rankCache = new ConcurrentHashMap<>();
    private final Map<String, Component> tierCache = new ConcurrentHashMap<>();

    /**
     * Creates the formatter.
     *
     * @param config   the settings
     * @param messages formats MiniMessage texts
     */
    public RankFormatter(@NotNull ConfigManager config, @NotNull MessageService messages) {
        this.config = config;
        this.messages = messages;
        config.onChange(changed -> {
            rankCache.clear();
            tierCache.clear();
        });
    }

    /**
     * Finds the tier of a rank.
     *
     * @param rank the rank, 0 for none
     * @return the tier, or {@code null} if there is no rank
     */
    public @Nullable RankTier tier(int rank) {
        if (rank <= 0) {
            return null;
        }
        PluginConfig current = config.current();
        for (RankTier tier : current.ranks().tiers()) {
            if (tier.contains(rank)) {
                return tier;
            }
        }
        // A gap in the configured tiers: use the lowest tier instead of showing nothing.
        return current.ranks().tiers().stream().max(Comparator.comparingInt(RankTier::to)).orElse(null);
    }

    /**
     * Writes a rank such as "#12" in the colours of its tier.
     *
     * @param rank the rank, 0 for none
     * @return the formatted rank
     */
    public @NotNull Component rank(int rank) {
        RankTier tier = tier(rank);
        if (tier == null) {
            return rank <= 0 ? messages.get(Message.LABEL_UNRANKED) : Component.text("#" + rank);
        }
        return rankCache.computeIfAbsent(rank,
                number -> messages.format(tier.rankFormat(), Tags.text("number", number)));
    }

    /**
     * Writes the name of a rank's tier.
     *
     * @param rank the rank, 0 for none
     * @return the formatted name
     */
    public @NotNull Component tierName(int rank) {
        RankTier tier = tier(rank);
        return tier == null ? messages.get(Message.LABEL_NO_TIER)
                : tierCache.computeIfAbsent(tier.id(), id -> messages.format(tier.name()));
    }

    /**
     * Returns the colour of a rank.
     *
     * @param rank the rank, 0 for none
     * @return the colour of its tier
     */
    public @NotNull TextColor color(int rank) {
        RankTier tier = tier(rank);
        return tier == null ? NamedTextColor.GRAY : tier.color();
    }

    /**
     * Creates the placeholders {@code <rank>}, {@code <number>} and {@code <tier>}.
     *
     * @param rank the rank, 0 for none
     * @return the placeholders
     */
    public @NotNull TagResolver tags(int rank) {
        return TagResolver.resolver(Tags.component("rank", rank(rank)), Tags.component("tier", tierName(rank)),
                Tags.raw("number", rank));
    }

    /**
     * Creates the placeholders {@code <hearts>}, {@code <potion>}, {@code <xp>} and {@code <slots>}.
     *
     * @param bonus the bonuses
     * @return the placeholders
     */
    public @NotNull TagResolver tags(@NotNull RankBonus bonus) {
        return TagResolver.resolver(Tags.text("hearts", Numbers.trim(bonus.hearts())),
                Tags.text("potion", potion(bonus)), Tags.text("xp", experience(bonus)),
                Tags.text("slots", bonus.inventorySlots()));
    }

    /**
     * Writes the potion bonus.
     *
     * @param bonus the bonuses
     * @return for example {@code 160%}
     */
    public static @NotNull String potion(@NotNull RankBonus bonus) {
        return Numbers.trim(bonus.potionPercent()) + "%";
    }

    /**
     * Writes the XP bonus.
     *
     * @param bonus the bonuses
     * @return for example {@code +40%}
     */
    public static @NotNull String experience(@NotNull RankBonus bonus) {
        return "+" + Numbers.trim(bonus.experiencePercent()) + "%";
    }
}
