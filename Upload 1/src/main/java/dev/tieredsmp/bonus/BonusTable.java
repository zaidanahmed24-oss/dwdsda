package dev.tieredsmp.bonus;

import dev.tieredsmp.config.settings.BonusSettings;
import org.jetbrains.annotations.NotNull;

/**
 * The bonuses of every special rank, calculated once when the config is loaded.
 *
 * <p>Bonuses are looked up on every potion effect and every XP orb, so the lookup has to be a plain array access.
 */
public final class BonusTable {

    private final RankBonus[] byRank;

    /**
     * Calculates the table.
     *
     * @param settings     the bonus section of the config
     * @param specialRanks the number of ranks that give bonuses
     */
    public BonusTable(@NotNull BonusSettings settings, int specialRanks) {
        this.byRank = new RankBonus[specialRanks + 1];
        for (int rank = 1; rank <= specialRanks; rank++) {
            byRank[rank] = calculate(settings, rank);
        }
    }

    /**
     * Looks up the bonuses of a rank.
     *
     * @param rank the rank, 0 for players without a rank
     * @return the bonuses, or {@link RankBonus#NONE} for ranks that are not special
     */
    public @NotNull RankBonus of(int rank) {
        return rank >= 1 && rank < byRank.length ? byRank[rank] : RankBonus.NONE;
    }

    /**
     * Finds the worst rank that has at least a number of extra inventory slots.
     *
     * @param slots the number of slots
     * @return the rank, or 0 if no rank has that many slots
     */
    public int worstRankWithSlots(int slots) {
        for (int rank = byRank.length - 1; rank >= 1; rank--) {
            if (byRank[rank].inventorySlots() >= slots) {
                return rank;
            }
        }
        return 0;
    }

    private static RankBonus calculate(BonusSettings settings, int rank) {
        double hearts = settings.hearts().enabled()
                ? settings.hearts().values().valueAt(rank).orElse(RankBonus.VANILLA_HEARTS) : RankBonus.VANILLA_HEARTS;
        double potion = settings.potionDuration().enabled()
                ? settings.potionDuration().values().valueAt(rank).orElse(100.0) / 100.0 : 1.0;
        double experience = settings.experience().enabled()
                ? 1.0 + settings.experience().values().valueAt(rank).orElse(0.0) / 100.0 : 1.0;
        long slots = settings.extraInventory().enabled()
                ? Math.round(settings.extraInventory().values().valueAt(rank).orElse(0.0)) : 0;
        return new RankBonus(hearts, potion, experience, Math.clamp(slots, 0, RankBonus.MAX_INVENTORY_SLOTS));
    }
}
