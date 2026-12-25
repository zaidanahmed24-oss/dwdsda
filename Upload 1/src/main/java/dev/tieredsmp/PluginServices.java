package dev.tieredsmp;

import dev.tieredsmp.admin.ConfigAdmin;
import dev.tieredsmp.admin.Diagnostics;
import dev.tieredsmp.admin.RankAdmin;
import dev.tieredsmp.animation.AnimationManager;
import dev.tieredsmp.bonus.BonusManager;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.gui.GuiManager;
import dev.tieredsmp.gui.ItemFactory;
import dev.tieredsmp.inventory.InventoryManager;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.player.ProfileManager;
import dev.tieredsmp.playtime.PlaytimeManager;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankManager;
import dev.tieredsmp.season.SeasonManager;
import dev.tieredsmp.util.PluginLog;
import org.jetbrains.annotations.NotNull;

/**
 * Everything commands and menus may need, passed to them through their constructors.
 *
 * <p>The managers themselves only receive the few services they really use. Commands and menus are the outermost layer
 * and touch almost every part of the plugin, so a bundle keeps their constructors readable.
 *
 * @param config      the settings
 * @param configAdmin changes the settings
 * @param messages    formats and sends texts
 * @param formatter   writes ranks and bonuses
 * @param items       creates menu items
 * @param effects     plays sounds
 * @param profiles    player data
 * @param ranks       ranks
 * @param rankAdmin   changes ranks for admins
 * @param bonuses     bonuses
 * @param season      seasons
 * @param animations  slot machines
 * @param inventories extra inventories
 * @param playtime    playtime
 * @param diagnostics status numbers
 * @param gui         opens menus
 * @param log         the logger
 */
public record PluginServices(@NotNull ConfigManager config, @NotNull ConfigAdmin configAdmin,
                             @NotNull MessageService messages, @NotNull RankFormatter formatter,
                             @NotNull ItemFactory items, @NotNull EffectPlayer effects,
                             @NotNull ProfileManager profiles, @NotNull RankManager ranks,
                             @NotNull RankAdmin rankAdmin, @NotNull BonusManager bonuses,
                             @NotNull SeasonManager season, @NotNull AnimationManager animations,
                             @NotNull InventoryManager inventories, @NotNull PlaytimeManager playtime,
                             @NotNull Diagnostics diagnostics, @NotNull GuiManager gui, @NotNull PluginLog log) {

    /**
     * Returns the active settings.
     *
     * @return a short form of {@code config().current()}
     */
    public @NotNull PluginConfig settings() {
        return config.current();
    }
}
