package dev.tieredsmp.gui.menu;

import dev.tieredsmp.PluginServices;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.gui.Menu;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerPreference;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Lets players switch off sounds, particles, titles and bars for themselves. */
public final class PreferencesMenu extends Menu {

    /**
     * Creates the menu.
     *
     * @param services the services of the plugin
     * @param viewer   who will see the menu
     */
    public PreferencesMenu(@NotNull PluginServices services, @NotNull Player viewer) {
        super(services, viewer, "preferences");
    }

    @Override
    protected void draw() {
        drawFrame();
        services.profiles().of(viewer).ifPresent(profile -> {
            for (PlayerPreference preference : PlayerPreference.values()) {
                boolean enabled = profile.wants(preference);
                icon(preference.configKey(), click -> {
                    profile.toggle(preference);
                    services.effects().play(viewer, SoundCue.MENU_TOGGLE);
                    services.gui().redrawIfOpen(this);
                }, Tags.component("state", services.messages().get(enabled ? Message.LABEL_ENABLED
                        : Message.LABEL_DISABLED)));
            }
        });
        icon("back", click -> open(new HubMenu(services, viewer)));
    }
}
