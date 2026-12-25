package dev.tieredsmp.rank;

import dev.tieredsmp.animation.machine.LightPattern;
import dev.tieredsmp.config.SectionReader;
import dev.tieredsmp.effect.SoundEffect;
import java.util.List;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

/**
 * A group of ranks that share a name, a colour and a winning screen, for example "Legendary" for ranks 2 to 5.
 *
 * @param id           name of the config section
 * @param from         best rank of the group
 * @param to           worst rank of the group
 * @param name         display name in MiniMessage format
 * @param rankFormat   how a rank number of this group is written, contains {@code <number>}
 * @param color        colour of particles
 * @param bossBarColor colour of the boss bar when the slot machine lands here
 * @param announce     whether a win is announced to the whole server
 * @param rollReward   money given by the slot machine
 * @param win          the winning screen of the slot machine
 */
public record RankTier(@NotNull String id, int from, int to, @NotNull String name, @NotNull String rankFormat,
                       @NotNull TextColor color, @NotNull BossBar.Color bossBarColor, boolean announce,
                       double rollReward, @NotNull WinStyle win) {

    /**
     * How the slot machine looks after it stopped on a rank of the group.
     *
     * @param headline   text in the title of the machine
     * @param digit      colour of the winning numbers
     * @param background colour behind the winning numbers
     * @param lights     colours of the marquee
     * @param pattern    movement of the marquee
     * @param coins      items raining down the machine, empty for no rain
     * @param sounds     the winning jingle
     */
    public record WinStyle(@NotNull String headline, @NotNull DyeColor digit, @NotNull DyeColor background,
                           @NotNull List<DyeColor> lights, @NotNull LightPattern pattern,
                           @NotNull List<Material> coins, @NotNull SoundEffect sounds) {
    }

    /**
     * Reads a tier from the config.
     *
     * @param id name of the section
     * @param in the section
     * @return the tier
     */
    public static @NotNull RankTier read(@NotNull String id, @NotNull SectionReader in) {
        int from = in.integer("from", 1, 99_999);
        int to = in.integer("to", 1, 99_999);
        if (to < from) {
            in.report("to", to, "a number that is not smaller than from");
            to = from;
        }
        SectionReader machine = in.section("machine");
        List<DyeColor> lights = machine.constants("lights", DyeColor.class);
        WinStyle win = new WinStyle(machine.text("headline"), machine.constant("digit", DyeColor.class),
                machine.constant("background", DyeColor.class), lights.isEmpty() ? List.of(DyeColor.WHITE) : lights,
                machine.constant("pattern", LightPattern.class), machine.materials("coins"),
                SoundEffect.read(machine, "sounds"));
        return new RankTier(id, from, to, in.text("name"), in.text("rank-format"), in.color("color"),
                in.constant("boss-bar", BossBar.Color.class), in.flag("announce"),
                in.decimal("roll-reward", 0, 1_000_000_000), win);
    }

    /**
     * Checks whether a rank belongs to this group.
     *
     * @param rank the rank
     * @return {@code true} if it does
     */
    public boolean contains(int rank) {
        return rank >= from && rank <= to;
    }
}
