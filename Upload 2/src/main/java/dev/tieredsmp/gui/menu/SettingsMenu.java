package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.config.settings.AnimationSettings;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.config.settings.SwapSettings;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Switches features on and off. Every click changes {@code config.yml} and is active at once. */
public final class SettingsMenu extends Menu {

    /** An option that is either on or off. */
    private record Switch(String icon, String path, Predicate<PluginConfig> state) {
    }

    /** An option with a few possible values. A click selects the next one. */
    private record Choice(String icon, String path, List<Object> values, Function<PluginConfig, Object> state) {

        private Object next(PluginConfig config) {
            // A value that is not in the list, such as a speed of 1.3, continues with the first one.
            return values.get((values.indexOf(state.apply(config)) + 1) % values.size());
        }
    }

    private static final List<Switch> SWITCHES = List.of(
            new Switch("hearts", "bonuses.hearts.enabled", config -> config.bonuses().hearts().enabled()),
            new Switch("potions", "bonuses.potion-duration.enabled",
                    config -> config.bonuses().potionDuration().enabled()),
            new Switch("experience", "bonuses.experience.enabled", config -> config.bonuses().experience().enabled()),
            new Switch("extra-inventory", "bonuses.extra-inventory.enabled",
                    config -> config.bonuses().extraInventory().enabled()),
            new Switch("rank-swap", "rank-swap.enabled", config -> config.swap().enabled()),
            new Switch("late-join", "ranks.late-joiners-get-vanilla-rank",
                    config -> config.ranks().lateJoinersGetVanillaRank()),
            new Switch("animation", "animation.enabled", config -> config.animation().enabled()),
            new Switch("lever", "animation.lever.enabled", config -> config.animation().leverEnabled()),
            new Switch("tab-list", "display.tab-list.enabled", config -> config.display().tabList().enabled()),
            new Switch("name-tag", "display.name-tag.enabled", config -> config.display().nameTag().enabled()),
            new Switch("chat", "display.chat.enabled", config -> config.display().chat().enabled()),
            new Switch("debug", "general.debug", config -> config.general().debug()));

    private static final List<Choice> CHOICES = List.of(
            new Choice("swap-mode", "rank-swap.mode", List.of(SwapSettings.Mode.ALWAYS,
                    SwapSettings.Mode.UPGRADE_ONLY), config -> config.swap().mode()),
            new Choice("screen", "animation.screen", List.of(AnimationSettings.Screen.GUI,
                    AnimationSettings.Screen.HUD), config -> config.animation().screen()),
            new Choice("speed", "animation.speed", List.of(0.5, 0.75, 1.0, 1.5, 2.0, 3.0),
                    config -> config.animation().speed()));

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     */
    public SettingsMenu(@NotNull PluginServices services, @NotNull Player viewer) {
        super(services, viewer, "settings");
    }

    @Override
    protected void draw() {
        drawFrame();
        PluginConfig config = services.settings();
        for (Switch option : SWITCHES) {
            boolean enabled = option.state().test(config);
            icon(option.icon(), click -> change(option.path(), !enabled), Tags.component("state",
                    services.messages().get(enabled ? Message.LABEL_ENABLED : Message.LABEL_DISABLED)));
        }
        for (Choice option : CHOICES) {
            icon(option.icon(), click -> change(option.path(), option.next(services.settings())),
                    Tags.text("value", option.state().apply(config)));
        }
        commonIcon("back", click -> open(new MainMenu(services, viewer)));
        commonIcon("close", click -> viewer.closeInventory());
    }

    /** The menu is drawn again by the {@link dev.tieredsmp.gui.GuiManager} as soon as the change is active. */
    private void change(String path, Object value) {
        services.effects().play(viewer, SoundCue.MENU_TOGGLE);
        services.configAdmin().set(viewer, path, value);
    }
}
