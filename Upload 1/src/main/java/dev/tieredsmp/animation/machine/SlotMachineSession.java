package dev.tieredsmp.animation.machine;

import dev.tieredsmp.animation.PlayerAnimation;
import dev.tieredsmp.bonus.RankBonus;
import dev.tieredsmp.config.settings.AnimationSettings;
import dev.tieredsmp.config.settings.IconTemplate;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.ParticleCue;
import dev.tieredsmp.effect.ParticleShapes;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.gui.ItemFactory;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankTier;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * The complete show for one player: intro, lever, spinning reels, winning screen and result.
 *
 * <p>The session is a small state machine. Every tick it draws one frame of the current {@link Phase} and moves on to
 * the next phase when the time is up. The rank is known from the start. It is only revealed when the last reel stops,
 * and it is revealed in any case, even if the player leaves in the middle of the show.
 */
public final class SlotMachineSession implements PlayerAnimation {

    /** The parts of the show in the order they are played. */
    private enum Phase { INTRO, POWER_ON, WAITING, LEVER, SPINNING, WIN, RESULT, DONE }

    private static final int TICKS_PER_SECOND = 20;
    private static final int LEVER_TICKS = 6;
    private static final int LEVER_FRAME_TICKS = 2;
    private static final int BUTTON_BLINK_TICKS = 8;
    private static final int FLASH_TICKS = 5;
    private static final int FLASH_COUNT = 8;
    private static final int COIN_TICKS = 3;
    private static final int COUNTDOWN_FROM = 3;
    private static final int ACTION_BAR_TICKS = 20;

    private final Player player;
    private final Tools tools;
    private final Spin spin;
    private final AnimationSettings settings;
    private final SlotMachine machine;
    private final MachineScreen screen;
    private final MachineHud hud;
    private final ParticleShapes shapes;
    private final RankTier tier;
    private final boolean special;

    private Phase phase = Phase.INTRO;
    private int tick;
    private int startDelay;
    /** True while the machine is shown as a menu, false while the reels are shown in the title. */
    private boolean onScreen;
    private boolean reopen;
    private boolean revealed;
    private int stoppedReels;
    private Mood mood = Mood.SPINNING;
    private int moodTick;
    private List<Player> particleViewers = List.of();

    /**
     * Everything the sessions of one ceremony share.
     *
     * @param assets    items and texts used by all machines
     * @param messages  formats texts
     * @param items     creates items
     * @param formatter writes ranks and bonuses
     * @param effects   plays sounds and particles
     */
    public record Tools(@NotNull MachineAssets assets, @NotNull MessageService messages, @NotNull ItemFactory items,
                        @NotNull RankFormatter formatter, @NotNull EffectPlayer effects) {
    }

    /**
     * What is played.
     *
     * @param rank            the rank the machine stops on
     * @param season          number of the season, shown in the intro
     * @param withIntro       whether titles and countdown are played first
     * @param sharedParticles whether players nearby see the particles too
     * @param startDelay      ticks to wait before anything happens
     * @param onReveal        runs once, at the moment the rank becomes known
     */
    public record Spin(int rank, int season, boolean withIntro, boolean sharedParticles, int startDelay,
                       @NotNull Runnable onReveal) {
    }

    /**
     * Creates the show.
     *
     * @param player who sees it
     * @param tools  shared services
     * @param spin   what is played
     */
    public SlotMachineSession(@NotNull Player player, @NotNull Tools tools, @NotNull Spin spin) {
        this.player = player;
        this.tools = tools;
        this.spin = spin;
        this.startDelay = spin.startDelay();
        this.settings = tools.assets().config().animation();
        this.machine = new SlotMachine(spin.rank(), tools.assets().config().ranks(), settings);
        this.screen = new MachineScreen(player, tools.assets(), machine.reelCount());
        this.hud = new MachineHud(player, settings, tools.messages(), tools.effects());
        this.shapes = new ParticleShapes(tools.effects());
        this.tier = Objects.requireNonNull(tools.formatter().tier(spin.rank()), "every rank has a tier");
        this.special = tools.assets().config().ranks().isSpecial(spin.rank());
        if (!spin.withIntro() || settings.timing().intro() == 0) {
            enter(Phase.POWER_ON);
        }
    }

    @Override
    public @NotNull Player player() {
        return player;
    }

    @Override
    public boolean protectsPlayer() {
        return settings.protectPlayers() && phase != Phase.DONE;
    }

    @Override
    public boolean tick() {
        if (startDelay > 0) {
            startDelay--;
            return true;
        }
        if (reopen) {
            reopen = false;
            showScreen(currentTitle());
        }
        Phase before = phase;
        switch (phase) {
            case INTRO -> tickIntro();
            case POWER_ON -> tickPowerOn();
            case WAITING -> tickWaiting();
            case LEVER -> tickLever();
            case SPINNING -> tickSpinning();
            case WIN -> tickWin();
            case RESULT -> tickResult();
            case DONE -> { }
        }
        if (phase == before) {
            tick++;
        }
        return phase != Phase.DONE;
    }

    @Override
    public void finishNow() {
        if (phase == Phase.DONE) {
            return;
        }
        phase = Phase.DONE;
        reveal();
        hud.hide();
        screen.close();
    }

    /**
     * Reacts to a click in the machine.
     *
     * @param slot the clicked slot
     */
    public void handleClick(int slot) {
        if (phase == Phase.WAITING && MachineLayout.isLever(slot)) {
            pullLever();
        }
    }

    /**
     * Reacts to the machine being closed. The show goes on in any case.
     *
     * @param byPlayer whether the player closed it. If another plugin opened its own menu, the machine must not fight
     *                 for the screen.
     */
    public void handleClose(boolean byPlayer) {
        if (screen.isChangingTitle() || !onScreen || phase == Phase.DONE) {
            return;
        }
        if (byPlayer && phase != Phase.WIN && settings.onClose() == AnimationSettings.OnClose.REOPEN) {
            // A menu cannot be opened while another one is closing, so this has to wait for the next tick.
            reopen = true;
            return;
        }
        onScreen = false;
        switch (phase) {
            case POWER_ON, WAITING, LEVER -> enter(Phase.SPINNING);
            case WIN -> enter(Phase.RESULT);
            default -> { }
        }
    }

    /**
     * Checks whether an inventory belongs to this machine.
     *
     * @param inventory the inventory
     * @return {@code true} if it is the screen of this machine
     */
    public boolean owns(@NotNull Inventory inventory) {
        return inventory.getHolder() == screen;
    }

    private void enter(Phase next) {
        phase = next;
        tick = 0;
    }

    // ---- Intro: titles and countdown --------------------------------------------------------------------------------

    private void tickIntro() {
        int length = settings.scaled(settings.timing().intro());
        int countdownStart = length / 2;
        if (tick == 0) {
            tools.effects().play(player, SoundCue.INTRO_START);
            hud.bar(settings.bossBar().intro(), Message.MACHINE_BAR_INTRO);
            particleViewers = tools.effects().viewersOf(player, spin.sharedParticles());
        }
        hud.barProgress((double) tick / length);
        if (tick < countdownStart) {
            if (tick % 2 == 0) {
                hud.frame(tools.assets().introTitle(tick / 2),
                        tools.messages().get(Message.MACHINE_INTRO_SUBTITLE, season()));
            }
        } else {
            tickCountdown(tick - countdownStart, length - countdownStart);
        }
        if (tick % 3 == 0) {
            double radius = 0.6 + 1.6 * tick / length;
            shapes.ring(particleViewers, ParticleCue.INTRO_RING, player.getLocation(), radius, 10, tick * 0.12,
                    tier.color());
        }
        if (tick >= length) {
            enter(Phase.POWER_ON);
        }
    }

    private void tickCountdown(int elapsed, int length) {
        int stepLength = Math.max(1, length / COUNTDOWN_FROM);
        int step = elapsed / stepLength;
        if (elapsed % stepLength == 0 && step < COUNTDOWN_FROM) {
            hud.frame(tools.assets().countdown(COUNTDOWN_FROM - step),
                    tools.messages().get(Message.MACHINE_COUNTDOWN_SUBTITLE));
            tools.effects().play(player, SoundCue.INTRO_COUNT, 1.0f + step * 0.25f);
        }
    }

    // ---- Power on: the menu opens and the lights go on --------------------------------------------------------------

    private void tickPowerOn() {
        if (tick == 0) {
            // The game does not show menus on the death screen or in bed.
            if (settings.screen() == AnimationSettings.Screen.HUD || player.isDead() || player.isSleeping()) {
                enter(Phase.SPINNING);
                return;
            }
            screen.drawCabinet();
            screen.put(MachineLayout.LOGO, logo(0));
            screen.put(MachineLayout.PLAYER, playerHead());
            screen.put(MachineLayout.BUTTON, tools.assets().part("button-spinning"));
            drawPowerOn(0.0);
            if (!showScreen(text("waiting"))) {
                enter(Phase.SPINNING);
                return;
            }
            tools.effects().play(player, SoundCue.MACHINE_POWER_ON);
        }
        int length = settings.scaled(settings.timing().powerOn());
        drawPowerOn(length == 0 ? 1.0 : (double) tick / length);
        if (tick >= length) {
            enter(settings.leverEnabled() ? Phase.WAITING : Phase.LEVER);
        }
    }

    private void drawPowerOn(double progress) {
        screen.drawLightsTurningOn(settings.lights().get(Mood.WAITING).colors(),
                (int) Math.ceil(progress * MachineLayout.LIGHTS.size()));
        screen.drawIdleReels((int) Math.floor(progress * machine.reelCount()));
    }

    // ---- Waiting: the player pulls the lever ------------------------------------------------------------------------

    private void tickWaiting() {
        int limit = settings.autoPullSeconds() * TICKS_PER_SECOND;
        if (tick >= limit) {
            pullLever();
            return;
        }
        if (tick % (TICKS_PER_SECOND * 2) == 0) {
            tools.effects().play(player, SoundCue.LEVER_READY);
        }
        if (tick % TICKS_PER_SECOND == 0) {
            hud.bar(settings.bossBar().moods().get(Mood.WAITING), Message.MACHINE_BAR_WAITING,
                    Tags.text("seconds", (limit - tick) / TICKS_PER_SECOND));
            hud.actionBar(Message.MACHINE_ACTION_WAITING);
        }
        if (tick % BUTTON_BLINK_TICKS == 0) {
            boolean bright = tick / BUTTON_BLINK_TICKS % 2 == 0;
            screen.put(MachineLayout.BUTTON, tools.assets().part(bright ? "button-ready" : "button-ready-off"));
        }
        drawMarquee(Mood.WAITING, tick);
        hud.barProgress(1.0 - (double) tick / limit);
    }

    private void pullLever() {
        enter(Phase.LEVER);
    }

    private void tickLever() {
        if (tick == 0) {
            tools.effects().play(player, SoundCue.LEVER_PULL);
            screen.put(MachineLayout.BUTTON, tools.assets().part("button-spinning"));
        }
        screen.drawLever(Math.min(2, tick / LEVER_FRAME_TICKS));
        if (tick >= LEVER_TICKS) {
            enter(Phase.SPINNING);
        }
    }

    // ---- Spinning: the reels stop one after another -----------------------------------------------------------------

    private void tickSpinning() {
        if (tick == 0) {
            particleViewers = tools.effects().viewersOf(player, spin.sharedParticles());
            stoppedReels = 0;
            showMood(machine.mood(0));
        }
        int stoppedNow = machine.stoppedReels(tick);
        if (stoppedNow > stoppedReels) {
            stoppedReels = stoppedNow;
            onReelStopped();
        }
        playReelSounds();
        if (tick % ACTION_BAR_TICKS == 0) {
            showPossibleRanks();
        }
        hud.barProgress((double) tick / machine.duration());

        if (onScreen) {
            screen.drawReels(machine, tick);
            // The lever swings back up by itself.
            screen.drawLever(Math.max(0, 2 - tick / LEVER_FRAME_TICKS));
            drawMarquee(mood, tick - moodTick);
        } else if (tick % 2 == 0) {
            hud.frame(hud.reelsAsTitle(machine, tick), tools.messages().get(Message.MACHINE_HUD_SUBTITLE));
        }
        if (tick % 4 == 0) {
            shapes.ring(particleViewers, ParticleCue.MACHINE_AURA, player.getLocation(), 1.1, 2, tick * 0.09,
                    tier.color());
        }
        if (tick >= machine.duration()) {
            enter(onScreen ? Phase.WIN : Phase.RESULT);
            reveal();
        }
    }

    private void onReelStopped() {
        tools.effects().play(player, SoundCue.REEL_STOP, 1.0f + 0.14f * (stoppedReels - 1));
        Mood next = machine.mood(stoppedReels);
        boolean isLastReel = stoppedReels == machine.reelCount();
        if (next != mood && !isLastReel) {
            if (next == Mood.HOT) {
                tools.effects().play(player, SoundCue.SPECIAL_GUARANTEED);
            } else if (next == Mood.COLD) {
                tools.effects().play(player, SoundCue.SPECIAL_LOST);
            }
        }
        showMood(next);
        showPossibleRanks();
        if (onScreen && !isLastReel) {
            screen.drawMeter(machine.tension(stoppedReels));
            screen.put(MachineLayout.LOGO, logo(stoppedReels));
            if (settings.liveTitle()) {
                showScreen(text("spinning"));
            }
        }
    }

    private void showMood(Mood next) {
        mood = next;
        moodTick = tick;
        BossBar.Color color = settings.bossBar().moods().get(next);
        switch (next) {
            case WAITING, SPINNING -> hud.bar(color, Message.MACHINE_BAR_SPINNING,
                    Tags.text("reel", Math.min(stoppedReels + 1, machine.reelCount())),
                    Tags.text("reels", machine.reelCount()));
            case SUSPENSE -> hud.bar(color, Message.MACHINE_BAR_SUSPENSE);
            case HOT -> hud.bar(color, Message.MACHINE_BAR_HOT);
            case COLD -> hud.bar(color, Message.MACHINE_BAR_COLD);
        }
    }

    private void showPossibleRanks() {
        if (stoppedReels == machine.reelCount()) {
            // The result is shown by reveal().
            return;
        }
        SlotMachine.Range range = machine.possibleRanks(stoppedReels);
        hud.actionBar(Message.MACHINE_ACTION_RANGE, Tags.text("from", range.from()), Tags.text("to", range.to()));
    }

    /** Clicks of the reel that stops next, and a heartbeat that gets faster with every stopped reel. */
    private void playReelSounds() {
        if (stoppedReels < machine.reelCount()) {
            Reel next = machine.reel(stoppedReels);
            boolean moved = tick > 0 && next.passedDigits(tick) > next.passedDigits(tick - 1);
            // At full speed every second click is enough. More would only be noise.
            if (moved && (tick % 2 == 0 || next.speedAt(tick) < 0.5)) {
                tools.effects().play(player, SoundCue.REEL_TICK, (float) (0.9 + next.speedAt(tick) * 0.7));
            }
        }
        if (mood == Mood.SUSPENSE || mood == Mood.HOT) {
            int beat = Math.max(8, 22 - stoppedReels * 4);
            if ((tick - moodTick) % beat == 0) {
                tools.effects().play(player, SoundCue.SUSPENSE, 1.0f + 0.1f * stoppedReels);
            }
        }
    }

    // ---- Win: the machine shows the prize ---------------------------------------------------------------------------

    private void tickWin() {
        RankTier.WinStyle style = tier.win();
        if (tick == 0) {
            screen.drawMeter(0);
            ItemStack result = resultItem();
            screen.put(MachineLayout.LOGO, result);
            screen.put(MachineLayout.BUTTON, result);
            if (settings.liveTitle()) {
                showScreen(text("result"));
            }
        }
        int flash = tick / FLASH_TICKS;
        screen.drawWin(machine, style, special && flash < FLASH_COUNT && flash % 2 == 1);
        screen.drawLights(style.pattern(), style.lights(), tick / 2);
        if (!style.coins().isEmpty()) {
            screen.drawCoins(style.coins(), tick / COIN_TICKS);
        }
        if (tick >= settings.scaled(settings.timing().winScreen())) {
            onScreen = false;
            screen.close();
            enter(Phase.RESULT);
        }
    }

    // ---- Result: the rank as a big title ----------------------------------------------------------------------------

    private void tickResult() {
        int length = settings.scaled(settings.timing().result());
        TextColor color = tier.color();
        if (tick == 0) {
            particleViewers = tools.effects().viewersOf(player, spin.sharedParticles());
            TagResolver tags = resultTags();
            hud.title(tools.messages().get(special ? Message.MACHINE_RESULT_TITLE
                            : Message.MACHINE_RESULT_TITLE_VANILLA, tags),
                    tools.messages().get(special ? Message.MACHINE_RESULT_SUBTITLE
                            : Message.MACHINE_RESULT_SUBTITLE_VANILLA, tags),
                    Duration.ofMillis(length * 50L * 2 / 3));
            tools.effects().spawn(particleViewers, special ? ParticleCue.WIN_BURST : ParticleCue.VANILLA_PUFF,
                    player.getLocation().add(0.0, 1.0, 0.0), color);
        }
        if (special) {
            shapes.helix(particleViewers, ParticleCue.WIN_HELIX, player.getLocation(), tick, color);
        }
        hud.barProgress(1.0 - (double) tick / length);
        if (tick >= length) {
            hud.hide();
            enter(Phase.DONE);
        }
    }

    /** Makes the rank known: bonuses start, the jingle plays and the boss bar shows the result. */
    private void reveal() {
        if (revealed) {
            return;
        }
        revealed = true;
        if (phase != Phase.DONE) {
            tools.effects().play(player, tier.win().sounds(), 1.0f);
            hud.bar(tier.bossBarColor(), Message.MACHINE_BAR_RESULT, resultTags());
            hud.actionBar(Message.MACHINE_BAR_RESULT, resultTags());
        }
        spin.onReveal().run();
    }

    // ---- Helpers ----------------------------------------------------------------------------------------------------

    private boolean showScreen(Component title) {
        screen.open(title);
        onScreen = screen.isOpen();
        return onScreen;
    }

    private Component currentTitle() {
        return text(phase == Phase.SPINNING ? "spinning" : "waiting");
    }

    private Component text(String id) {
        return tools.messages().format(tools.assets().template().text(id), MachineHud.reelsTag(machine, tick),
                Tags.component("headline", tools.messages().format(tier.win().headline())), resultTags());
    }

    private void drawMarquee(Mood current, int elapsed) {
        AnimationSettings.LightShow show = settings.lights().get(current);
        screen.drawLights(show.pattern(), show.colors(), elapsed / show.ticks());
    }

    private ItemStack logo(int stopped) {
        SlotMachine.Range range = machine.possibleRanks(stopped);
        return tools.items().create(tools.assets().template().icon("logo"), season(),
                Tags.text("from", range.from()), Tags.text("to", range.to()));
    }

    private ItemStack playerHead() {
        IconTemplate icon = tools.assets().template().icon("player").withMaterial(Material.PLAYER_HEAD);
        return tools.items().createHead(icon, player.getUniqueId(), player.getName(),
                Tags.text("player", player.getName()));
    }

    private ItemStack resultItem() {
        return tools.items().create(tools.assets().template().icon("result"), resultTags());
    }

    private TagResolver resultTags() {
        RankBonus bonus = tools.assets().config().bonusTable().of(spin.rank());
        return TagResolver.resolver(tools.formatter().tags(spin.rank()), tools.formatter().tags(bonus));
    }

    private TagResolver season() {
        return Tags.text("season", spin.season());
    }
}
