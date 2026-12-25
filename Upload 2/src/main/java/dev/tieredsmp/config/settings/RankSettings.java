package dev.tieredsmp.config.settings;

import dev.tieredsmp.config.SectionReader;
import dev.tieredsmp.rank.RankTier;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code ranks} section.
 *
 * @param maxRank                    the worst rank
 * @param specialRanks               ranks 1 to this number give bonuses
 * @param distribution               how special ranks are dealt to a small number of players
 * @param lateJoinersGetVanillaRank  whether new players get a rank without bonuses during a season
 * @param tiers                      groups of ranks with a common look
 */
public record RankSettings(int maxRank, int specialRanks, @NotNull Distribution distribution,
                           boolean lateJoinersGetVanillaRank, @NotNull List<RankTier> tiers) {

    /** How special ranks are dealt when there are fewer players than special ranks. */
    public enum Distribution {
        /** Any special rank can be drawn. */
        RANDOM,
        /** Only the best special ranks are dealt. */
        COMPACT
    }

    /** Tier whose values are used for options the admin left out in a tier of their own. */
    private static final String TEMPLATE_TIER = "vanilla";

    static RankSettings read(SectionReader in) {
        int maxRank = in.integer("max-rank", 2, 99_999);
        int specialRanks = in.integer("special-ranks", 1, 1_000);
        if (specialRanks >= maxRank) {
            in.report("special-ranks", specialRanks, "a number smaller than max-rank");
            specialRanks = Math.min(40, maxRank - 1);
        }
        SectionReader tierSection = in.section("tiers");
        List<RankTier> tiers = new ArrayList<>();
        // An empty section would leave ranks without any look, so the bundled tiers are used then.
        for (String id : tierSection.ownKeys().isEmpty() ? tierSection.allKeys() : tierSection.ownKeys()) {
            tiers.add(RankTier.read(id, tierSection.section(id, TEMPLATE_TIER)));
        }
        return new RankSettings(maxRank, specialRanks, in.constant("distribution", Distribution.class),
                in.flag("late-joiners-get-vanilla-rank"), List.copyOf(tiers));
    }

    /**
     * Checks whether a rank gives bonuses.
     *
     * @param rank the rank, 0 for players without a rank
     * @return {@code true} for ranks 1 to {@link #specialRanks()}
     */
    public boolean isSpecial(int rank) {
        return rank >= 1 && rank <= specialRanks;
    }

    /**
     * Checks whether a rank exists.
     *
     * @param rank the number
     * @return {@code true} for 1 to {@link #maxRank()}
     */
    public boolean isValid(int rank) {
        return rank >= 1 && rank <= maxRank;
    }
}
