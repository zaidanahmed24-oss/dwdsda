package dev.tieredsmp.config.settings;

import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.bonus.RankCurve;
import dev.tieredsmp.config.SectionReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.jetbrains.annotations.NotNull;

/**
 * The {@code bonuses} section.
 *
 * @param hearts         extra hearts
 * @param potionDuration longer potion effects
 * @param experience     more XP
 * @param extraInventory slots of the {@code /einv} inventory
 */
public record BonusSettings(@NotNull Hearts hearts, @NotNull PotionDuration potionDuration,
                            @NotNull Experience experience, @NotNull ExtraInventory extraInventory) {

    /**
     * Extra hearts.
     *
     * @param enabled       whether the bonus is active
     * @param healNewHearts whether new hearts start filled
     * @param values        total hearts per rank
     */
    public record Hearts(boolean enabled, boolean healNewHearts, @NotNull RankCurve values) {
    }

    /**
     * Longer potion effects.
     *
     * @param enabled        whether the bonus is active
     * @param includeHarmful whether harmful effects last longer too
     * @param ignoredCauses  sources of effects that keep their normal duration
     * @param values         duration in percent per rank, 100 is vanilla
     */
    public record PotionDuration(boolean enabled, boolean includeHarmful,
                                 @NotNull Set<EntityPotionEffectEvent.Cause> ignoredCauses,
                                 @NotNull RankCurve values) {
    }

    /**
     * More XP.
     *
     * @param enabled whether the bonus is active
     * @param values  extra XP in percent per rank, 0 is vanilla
     */
    public record Experience(boolean enabled, @NotNull RankCurve values) {
    }

    /**
     * Slots of the extra inventory.
     *
     * @param enabled whether the bonus is active
     * @param values  slots per rank
     */
    public record ExtraInventory(boolean enabled, @NotNull RankCurve values) {
    }

    /** Most hearts Minecraft can handle (a maximum health of 1024). */
    private static final double MAX_HEARTS = 512.0;

    static BonusSettings read(SectionReader in) {
        SectionReader hearts = in.section("hearts");
        SectionReader potion = in.section("potion-duration");
        SectionReader experience = in.section("experience");
        SectionReader inventory = in.section("extra-inventory");
        return new BonusSettings(
                new Hearts(hearts.flag("enabled"), hearts.flag("heal-new-hearts"),
                        curve(hearts, RankBonus.VANILLA_HEARTS, MAX_HEARTS)),
                new PotionDuration(potion.flag("enabled"), potion.flag("include-harmful-effects"),
                        Set.copyOf(potion.constants("ignored-causes", EntityPotionEffectEvent.Cause.class)),
                        curve(potion, 100, 10_000)),
                new Experience(experience.flag("enabled"), curve(experience, 0, 10_000)),
                new ExtraInventory(inventory.flag("enabled"), curve(inventory, 0, RankBonus.MAX_INVENTORY_SLOTS)));
    }

    /** Reads the {@code values} list of a bonus. Entries that are not a rank or not a number are skipped. */
    private static RankCurve curve(SectionReader bonus, double min, double max) {
        SectionReader values = bonus.section("values");
        Map<Integer, Double> points = new HashMap<>();
        for (String key : values.ownKeys()) {
            if (key.matches("[1-9][0-9]{0,4}")) {
                points.put(Integer.parseInt(key), values.decimal(key, min, max));
            } else {
                bonus.report("values", key, "a rank number as key");
            }
        }
        return new RankCurve(points);
    }
}
