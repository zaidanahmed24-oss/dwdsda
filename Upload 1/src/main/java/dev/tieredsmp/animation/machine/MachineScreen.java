package dev.tieredsmp.animation.machine;

import dev.tieredsmp.config.settings.AnimationSettings;
import dev.tieredsmp.config.settings.AnimationSettings.DigitLook;
import dev.tieredsmp.rank.RankTier;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Draws a slot machine into a menu.
 *
 * <p>The screen only draws what it is told to and knows nothing about time or rules. It remembers what every slot shows
 * and skips slots that did not change, so a frame usually sends only a few items to the player.
 */
final class MachineScreen implements InventoryHolder {

    /** Digits that move faster than this (per tick) are drawn blurred. */
    private static final double BLUR_SPEED = 0.62;

    private static final int ROW_ABOVE = 0;
    private static final int ROW_PAYLINE = 1;
    private static final int ROW_BELOW = 2;

    private final Player player;
    private final MachineAssets assets;
    private final MachineLayout layout;
    private final AnimationSettings.ReelLook looks;
    private final ItemStack[] shown = new ItemStack[MachineLayout.SIZE];
    private Inventory inventory;
    private boolean changingTitle;

    /**
     * Creates the screen. It is not visible before {@link #open(Component)}.
     *
     * @param player the viewer
     * @param assets shared items
     * @param reels  number of reels
     */
    MachineScreen(@NotNull Player player, @NotNull MachineAssets assets, int reels) {
        this.player = player;
        this.assets = assets;
        this.layout = new MachineLayout(reels);
        this.looks = assets.config().animation().reels();
        this.inventory = Bukkit.createInventory(this, MachineLayout.SIZE, Component.empty());
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    /**
     * Shows the machine, or changes its title while it is open. Minecraft cannot rename an open menu, so the same
     * content is opened again under the new title. The player does not notice anything except the new text.
     *
     * @param title the title
     */
    void open(@NotNull Component title) {
        Inventory renamed = Bukkit.createInventory(this, MachineLayout.SIZE, title);
        renamed.setContents(shown);
        changingTitle = true;
        try {
            inventory = renamed;
            player.openInventory(renamed);
        } finally {
            changingTitle = false;
        }
    }

    /**
     * Checks whether the menu is only closed to change its title.
     *
     * @return {@code true} while {@link #open(Component)} runs
     */
    boolean isChangingTitle() {
        return changingTitle;
    }

    /**
     * Checks whether the player looks at the machine.
     *
     * @return {@code true} if the menu is open
     */
    boolean isOpen() {
        return player.getOpenInventory().getTopInventory() == inventory;
    }

    /**
     * Places an item, if the slot does not show it already.
     *
     * @param slot the slot
     * @param item the item, compared by identity
     */
    void put(int slot, @NotNull ItemStack item) {
        if (shown[slot] != item) {
            shown[slot] = item;
            inventory.setItem(slot, item);
        }
    }

    /** Draws the parts that never move. */
    void drawCabinet() {
        put(MachineLayout.PAYLINE_ARROW, assets.part("payline"));
        put(MachineLayout.PAYTABLE, assets.paytable());
        drawSeparators();
        drawMeter(0);
        drawLever(0);
    }

    private void drawSeparators() {
        for (int separator = 0; separator < layout.separatorCount(); separator++) {
            put(layout.separatorSlot(separator, ROW_ABOVE), assets.part("separator"));
            put(layout.separatorSlot(separator, ROW_PAYLINE), assets.part("payline-separator"));
            put(layout.separatorSlot(separator, ROW_BELOW), assets.part("separator"));
        }
    }

    /**
     * Draws the reels before the lever is pulled.
     *
     * @param litReels number of reels that are switched on, counted from the left
     */
    void drawIdleReels(int litReels) {
        for (int reel = 0; reel < layout.reelCount(); reel++) {
            if (reel < litReels) {
                drawReel(reel, SlotMachine.IDLE_DIGIT, looks.spinning(), looks.neighbours());
            } else {
                for (int row = 0; row < layout.visibleRows(); row++) {
                    put(layout.reelSlot(reel, row), assets.part("panel"));
                }
            }
        }
    }

    /**
     * Draws the spinning reels.
     *
     * @param machine the spin
     * @param tick    ticks since the lever was pulled
     */
    void drawReels(@NotNull SlotMachine machine, int tick) {
        for (int index = 0; index < machine.reelCount(); index++) {
            Reel reel = machine.reel(index);
            int digit = reel.digitAt(tick);
            if (reel.isStoppedAt(tick)) {
                drawReel(index, digit, stoppedLook(machine.mood(index + 1)), looks.neighbours());
            } else if (reel.speedAt(tick) > BLUR_SPEED) {
                drawReel(index, digit, looks.blurred(), looks.blurred());
            } else {
                drawReel(index, digit, looks.spinning(), looks.neighbours());
            }
        }
    }

    /**
     * Draws the winning digits.
     *
     * @param machine  the finished spin
     * @param style    colours of the tier
     * @param inverted whether digit and background change places, used for flashing
     */
    void drawWin(@NotNull SlotMachine machine, @NotNull RankTier.WinStyle style, boolean inverted) {
        DigitLook look = inverted ? new DigitLook(style.background(), style.digit())
                : new DigitLook(style.digit(), style.background());
        int end = machine.duration();
        for (int index = 0; index < machine.reelCount(); index++) {
            drawReel(index, machine.reel(index).digitAt(end), look, looks.neighbours());
        }
    }

    private void drawReel(int reel, int digit, DigitLook center, DigitLook neighbours) {
        // The reels turn downwards, so the next digit comes in from the top.
        put(layout.reelSlot(reel, ROW_ABOVE), assets.digit(neighbours, (digit + 1) % 10));
        put(layout.reelSlot(reel, ROW_PAYLINE), assets.digit(center, digit));
        put(layout.reelSlot(reel, ROW_BELOW), assets.digit(neighbours, (digit + 9) % 10));
    }

    private DigitLook stoppedLook(Mood mood) {
        return switch (mood) {
            case HOT -> looks.stoppedHot();
            case COLD -> looks.stoppedCold();
            case WAITING, SPINNING, SUSPENSE -> looks.stopped();
        };
    }

    /**
     * Draws the marquee.
     *
     * @param pattern the movement
     * @param colors  the palette
     * @param step    number of steps since the pattern started
     */
    void drawLights(@NotNull LightPattern pattern, @NotNull List<DyeColor> colors, long step) {
        List<Integer> slots = MachineLayout.LIGHTS;
        for (int light = 0; light < slots.size(); light++) {
            int color = pattern.colorIndex(light, slots.size(), step, colors.size());
            put(slots.get(light), assets.light(colors.get(color)));
        }
    }

    /**
     * Draws the marquee while the machine is switched on, one light after another.
     *
     * @param colors the palette
     * @param lit    number of lights that are on
     */
    void drawLightsTurningOn(@NotNull List<DyeColor> colors, int lit) {
        List<Integer> slots = MachineLayout.LIGHTS;
        for (int light = 0; light < slots.size(); light++) {
            put(slots.get(light), light < lit ? assets.light(colors.get(light % colors.size()))
                    : assets.part("panel"));
        }
    }

    /**
     * Draws the lever.
     *
     * @param position 0 for up, 1 for half way, 2 for down
     */
    void drawLever(int position) {
        List<Integer> slots = MachineLayout.LEVER;
        for (int row = 0; row < slots.size(); row++) {
            String part = row == position ? "lever-knob" : row > position ? "lever-rod" : "lever-empty";
            put(slots.get(row), assets.part(part));
        }
    }

    /**
     * Draws the tension meter.
     *
     * @param level number of lamps that are on, 0 to 6
     */
    void drawMeter(int level) {
        List<Integer> slots = MachineLayout.METER;
        for (int lamp = 0; lamp < slots.size(); lamp++) {
            String part = lamp >= level ? "meter-off" : lamp < 2 ? "meter-low" : lamp < 4 ? "meter-medium"
                    : "meter-high";
            put(slots.get(lamp), assets.part(part));
        }
    }

    /**
     * Lets coins rain down between the reels and pile up at the bottom.
     *
     * @param coins the items
     * @param step  number of steps since the win
     */
    void drawCoins(@NotNull List<Material> coins, int step) {
        int rows = layout.visibleRows();
        for (int column = 0; column < layout.separatorCount(); column++) {
            for (int row = 0; row < rows; row++) {
                // Every column has a gap of one row between two coins, and neighbouring columns are shifted.
                int phase = Math.floorMod(step - row + column * 2, rows + 1);
                boolean isCoin = phase % 2 == 0 && step >= row;
                int coin = Math.floorMod(step - row + column * 3, coins.size());
                put(layout.separatorSlot(column, row),
                        isCoin ? assets.coin(coins.get(coin)) : assets.part("separator"));
            }
        }
        List<Integer> tray = MachineLayout.METER;
        for (int i = 0; i < tray.size(); i++) {
            if (step >= 3 + i * 2) {
                put(tray.get(i), assets.coin(coins.get(i % coins.size())));
            }
        }
    }

    /** Closes the menu if it is still open. */
    void close() {
        if (isOpen()) {
            player.closeInventory();
        }
    }
}
