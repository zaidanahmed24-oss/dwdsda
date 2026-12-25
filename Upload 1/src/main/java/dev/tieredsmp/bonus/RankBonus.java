package dev.tieredsmp.bonus;

/**
 * Everything a rank gives to its owner.
 *
 * @param hearts               total number of hearts, vanilla is 10
 * @param potionMultiplier     factor for the duration of potion effects, vanilla is 1.0
 * @param experienceMultiplier factor for XP gained from orbs, vanilla is 1.0
 * @param inventorySlots       usable slots in the extra inventory, vanilla is 0
 */
public record RankBonus(double hearts, double potionMultiplier, double experienceMultiplier, int inventorySlots) {

    /** Hearts of a player without any bonus. */
    public static final double VANILLA_HEARTS = 10.0;

    /** The most slots an extra inventory can have (six full rows). */
    public static final int MAX_INVENTORY_SLOTS = 54;

    /** No bonus at all: the player plays vanilla Minecraft. */
    public static final RankBonus NONE = new RankBonus(VANILLA_HEARTS, 1.0, 1.0, 0);

    /**
     * The potion bonus the way it is written in the config.
     *
     * @return 100 for vanilla, 200 for double duration
     */
    public double potionPercent() {
        return potionMultiplier * 100.0;
    }

    /**
     * The XP bonus the way it is written in the config.
     *
     * @return 0 for vanilla, 100 for double XP
     */
    public double experiencePercent() {
        return (experienceMultiplier - 1.0) * 100.0;
    }
}
