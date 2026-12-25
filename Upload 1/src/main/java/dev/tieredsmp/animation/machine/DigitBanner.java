package dev.tieredsmp.animation.machine;

import java.util.List;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;
import org.jetbrains.annotations.NotNull;

/**
 * Paints the digits 0 to 9 on banners.
 *
 * <p>Banners are the only items that can show a readable digit without a resource pack or downloaded skins. Every digit
 * is built from Minecraft's own banner patterns: first the strokes in the digit colour, then patterns in the background
 * colour that cut away what is too much, and finally a border.
 */
final class DigitBanner {

    /** One layer of a digit. */
    private record Layer(PatternType pattern, boolean isStroke) {
    }

    private static final List<List<Layer>> DIGITS = List.of(
            // 0
            List.of(stroke(PatternType.STRIPE_TOP), stroke(PatternType.STRIPE_BOTTOM),
                    stroke(PatternType.STRIPE_LEFT), stroke(PatternType.STRIPE_RIGHT)),
            // 1
            List.of(stroke(PatternType.STRIPE_CENTER), stroke(PatternType.SQUARE_TOP_LEFT),
                    cut(PatternType.CURLY_BORDER), stroke(PatternType.STRIPE_BOTTOM)),
            // 2
            List.of(stroke(PatternType.STRIPE_TOP), cut(PatternType.RHOMBUS), stroke(PatternType.STRIPE_BOTTOM),
                    stroke(PatternType.STRIPE_DOWNLEFT)),
            // 3
            List.of(stroke(PatternType.STRIPE_BOTTOM), stroke(PatternType.STRIPE_MIDDLE),
                    stroke(PatternType.STRIPE_TOP), cut(PatternType.CURLY_BORDER), stroke(PatternType.STRIPE_RIGHT)),
            // 4
            List.of(stroke(PatternType.HALF_HORIZONTAL), cut(PatternType.STRIPE_CENTER),
                    cut(PatternType.STRIPE_BOTTOM), stroke(PatternType.STRIPE_RIGHT),
                    stroke(PatternType.STRIPE_MIDDLE)),
            // 5
            List.of(stroke(PatternType.STRIPE_BOTTOM), cut(PatternType.RHOMBUS), stroke(PatternType.STRIPE_TOP),
                    stroke(PatternType.STRIPE_DOWNRIGHT)),
            // 6
            List.of(stroke(PatternType.STRIPE_BOTTOM), stroke(PatternType.STRIPE_RIGHT),
                    cut(PatternType.HALF_HORIZONTAL), stroke(PatternType.STRIPE_MIDDLE),
                    stroke(PatternType.STRIPE_LEFT), stroke(PatternType.STRIPE_TOP)),
            // 7
            List.of(stroke(PatternType.STRIPE_TOP), stroke(PatternType.STRIPE_DOWNLEFT)),
            // 8
            List.of(stroke(PatternType.STRIPE_TOP), stroke(PatternType.STRIPE_LEFT),
                    stroke(PatternType.STRIPE_MIDDLE), stroke(PatternType.STRIPE_BOTTOM),
                    stroke(PatternType.STRIPE_RIGHT)),
            // 9
            List.of(stroke(PatternType.STRIPE_LEFT), cut(PatternType.HALF_HORIZONTAL_BOTTOM),
                    stroke(PatternType.STRIPE_MIDDLE), stroke(PatternType.STRIPE_TOP),
                    stroke(PatternType.STRIPE_RIGHT), stroke(PatternType.STRIPE_BOTTOM)));

    private DigitBanner() {
    }

    /**
     * Creates a banner with a digit.
     *
     * @param digit      the digit from 0 to 9
     * @param color      colour of the digit
     * @param background colour behind the digit
     * @return the banner, without a tooltip
     */
    static @NotNull ItemStack create(int digit, @NotNull DyeColor color, @NotNull DyeColor background) {
        ItemStack banner = new ItemStack(Material.valueOf(background.name() + "_BANNER"));
        banner.editMeta(BannerMeta.class, meta -> {
            for (Layer layer : DIGITS.get(digit)) {
                meta.addPattern(new Pattern(layer.isStroke() ? color : background, layer.pattern()));
            }
            meta.addPattern(new Pattern(background, PatternType.BORDER));
            meta.setHideTooltip(true);
        });
        return banner;
    }

    private static Layer stroke(PatternType pattern) {
        return new Layer(pattern, true);
    }

    private static Layer cut(PatternType pattern) {
        return new Layer(pattern, false);
    }
}
