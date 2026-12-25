package dev.tieredsmp.rank;

import dev.tieredsmp.api.PlayerRankChangeEvent;
import dev.tieredsmp.api.RankChangeCause;
import dev.tieredsmp.effect.EffectPlayer;
import dev.tieredsmp.effect.SoundCue;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/** Tells players about changes of their rank that have no show of their own. */
public final class RankNotifier implements Listener {

    private final MessageService messages;
    private final RankFormatter formatter;
    private final EffectPlayer effects;

    /**
     * Creates the notifier.
     *
     * @param messages  sends messages
     * @param formatter writes ranks
     * @param effects   plays sounds
     */
    public RankNotifier(@NotNull MessageService messages, @NotNull RankFormatter formatter,
                        @NotNull EffectPlayer effects) {
        this.messages = messages;
        this.formatter = formatter;
        this.effects = effects;
    }

    /**
     * Sends the message that fits to the change.
     *
     * @param event the change
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRankChange(@NotNull PlayerRankChangeEvent event) {
        Player player = Bukkit.getPlayer(event.getPlayerId());
        // Kills have their own messages, and hidden ranks are announced by the slot machine.
        if (player == null || event.isHidden() || event.getCause() == RankChangeCause.KILL
                || event.getOldRank() == event.getNewRank()) {
            return;
        }
        if (event.getCause() == RankChangeCause.LATE_JOIN) {
            messages.send(player, Message.SEASON_LATE_JOIN, formatter.tags(event.getNewRank()));
        } else if (event.getNewRank() == 0) {
            messages.send(player, Message.RANK_NOW_UNRANKED);
        } else {
            messages.send(player, Message.RANK_NOW, formatter.tags(event.getNewRank()));
        }
        effects.play(player, SoundCue.RANK_CHANGED);
    }
}
