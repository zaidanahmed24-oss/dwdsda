package dev.tieredsmp.admin;

import dev.tieredsmp.api.RankChangeCause;
import dev.tieredsmp.bonus.BonusManager;
import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.inventory.InventoryManager;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import dev.tieredsmp.rank.RankFormatter;
import dev.tieredsmp.rank.RankManager;
import dev.tieredsmp.season.SeasonManager;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.kyori.adventure.audience.Audience;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Rank changes made by admins. Commands and menus both use this class, so they behave and answer the same. */
public final class RankAdmin {

    private final ConfigManager config;
    private final RankManager ranks;
    private final RankFormatter formatter;
    private final BonusManager bonuses;
    private final InventoryManager inventories;
    private final SeasonManager season;
    private final MessageService messages;

    /**
     * Creates the actions.
     *
     * @param config      the settings
     * @param ranks       changes ranks
     * @param formatter   writes ranks
     * @param bonuses     knows and lends bonuses
     * @param inventories the extra inventories
     * @param season      runs the slot machine
     * @param messages    answers the admin
     */
    public RankAdmin(@NotNull ConfigManager config, @NotNull RankManager ranks, @NotNull RankFormatter formatter,
                     @NotNull BonusManager bonuses, @NotNull InventoryManager inventories,
                     @NotNull SeasonManager season, @NotNull MessageService messages) {
        this.config = config;
        this.ranks = ranks;
        this.formatter = formatter;
        this.bonuses = bonuses;
        this.inventories = inventories;
        this.season = season;
        this.messages = messages;
    }

    /**
     * Gives a player a certain rank. A previous owner gets the player's old rank.
     *
     * @param admin  gets the answer
     * @param target the player
     * @param rank   the new rank
     */
    public void set(@NotNull Audience admin, @NotNull PlayerProfile target, int rank) {
        if (isSpinning(admin, target)) {
            return;
        }
        if (target.rank() == rank) {
            messages.send(admin, Message.RANK_ALREADY_HAS, Tags.text("player", target.name()), formatter.tags(rank));
            return;
        }
        Optional<PlayerProfile> previous = ranks.assign(target, rank, RankChangeCause.ADMIN);
        if (previous.isPresent()) {
            messages.send(admin, Message.RANK_SET_WITH_SWAP, Tags.text("player", target.name()), formatter.tags(rank),
                    Tags.text("other", previous.get().name()),
                    Tags.component("other_rank", formatter.rank(previous.get().rank())));
        } else {
            messages.send(admin, Message.RANK_SET, Tags.text("player", target.name()), formatter.tags(rank));
        }
    }

    /**
     * Takes a player's rank away.
     *
     * @param admin  gets the answer
     * @param target the player
     */
    public void remove(@NotNull Audience admin, @NotNull PlayerProfile target) {
        if (isSpinning(admin, target)) {
            return;
        }
        if (!target.hasRank()) {
            messages.send(admin, Message.RANK_HAS_NONE, Tags.text("player", target.name()));
            return;
        }
        ranks.remove(target, RankChangeCause.ADMIN);
        messages.send(admin, Message.RANK_REMOVED, Tags.text("player", target.name()));
    }

    /**
     * Swaps the ranks of two players.
     *
     * @param admin  gets the answer
     * @param first  one player
     * @param second the other player
     */
    public void swap(@NotNull Audience admin, @NotNull PlayerProfile first, @NotNull PlayerProfile second) {
        if (isSpinning(admin, first) || isSpinning(admin, second)) {
            return;
        }
        if (first.uniqueId().equals(second.uniqueId())) {
            messages.send(admin, Message.RANK_SWAP_SAME);
            return;
        }
        if (!first.hasRank() && !second.hasRank()) {
            messages.send(admin, Message.RANK_SWAP_NOTHING);
            return;
        }
        ranks.swap(first, second, RankChangeCause.ADMIN);
        messages.send(admin, Message.RANK_SWAPPED, Tags.text("first", first.name()),
                Tags.component("first_rank", formatter.rank(first.rank())), Tags.text("second", second.name()),
                Tags.component("second_rank", formatter.rank(second.rank())));
    }

    /**
     * Moves a player up. Players without bonuses go straight to the weakest special rank, because all ranks below it
     * are the same.
     *
     * @param admin  gets the answer
     * @param target the player
     * @param steps  number of ranks
     */
    public void promote(@NotNull Audience admin, @NotNull PlayerProfile target, int steps) {
        if (isSpinning(admin, target)) {
            return;
        }
        int weakestSpecial = config.current().ranks().specialRanks();
        if (target.rank() == 1) {
            messages.send(admin, Message.RANK_BEST_ALREADY, Tags.text("player", target.name()));
        } else if (config.current().ranks().isSpecial(target.rank())) {
            set(admin, target, Math.max(1, target.rank() - steps));
        } else {
            set(admin, target, weakestSpecial);
        }
    }

    /**
     * Moves a player down. Below the weakest special rank the player gets a random rank without bonuses.
     *
     * @param admin  gets the answer
     * @param target the player
     * @param steps  number of ranks
     */
    public void demote(@NotNull Audience admin, @NotNull PlayerProfile target, int steps) {
        if (isSpinning(admin, target)) {
            return;
        }
        if (!target.hasRank()) {
            messages.send(admin, Message.RANK_HAS_NONE, Tags.text("player", target.name()));
            return;
        }
        if (!config.current().ranks().isSpecial(target.rank())) {
            messages.send(admin, Message.RANK_WORST_ALREADY, Tags.text("player", target.name()));
            return;
        }
        int wanted = target.rank() + steps;
        OptionalInt rank = config.current().ranks().isSpecial(wanted) ? OptionalInt.of(wanted)
                : ranks.randomVanillaRank();
        if (rank.isPresent()) {
            set(admin, target, rank.getAsInt());
        } else {
            messages.send(admin, Message.RANK_NO_FREE);
        }
    }

    /**
     * Gives a player a new random rank.
     *
     * @param admin    gets the answer
     * @param target   the player
     * @param animated whether the slot machine is used. Only possible for online players.
     */
    public void randomize(@NotNull Audience admin, @NotNull PlayerProfile target, boolean animated) {
        if (isSpinning(admin, target)) {
            return;
        }
        Player online = Bukkit.getPlayer(target.uniqueId());
        if (animated && online != null) {
            season.reroll(admin, List.of(online));
            return;
        }
        int rank = ranks.deal(List.of(target), RankChangeCause.ADMIN).getOrDefault(target, 0);
        if (rank == 0) {
            messages.send(admin, Message.RANK_NO_FREE);
        } else {
            messages.send(admin, Message.RANK_SET, Tags.text("player", target.name()), formatter.tags(rank));
        }
    }

    /**
     * Applies a player's bonuses again, for example after another plugin changed the maximum health.
     *
     * @param admin   gets the answer
     * @param player  the player
     * @param profile the player's data
     */
    public void reapplyBonuses(@NotNull Audience admin, @NotNull Player player, @NotNull PlayerProfile profile) {
        bonuses.apply(player);
        messages.send(admin, Message.RANK_BONUS_APPLIED, Tags.text("player", player.getName()),
                formatter.tags(bonuses.of(profile)));
    }

    /**
     * Lends a player the bonuses of a rank until the player leaves. The player's rank does not change.
     *
     * @param admin  gets the answer
     * @param player the player
     * @param rank   the rank whose bonuses are lent
     */
    public void lendBonuses(@NotNull Audience admin, @NotNull Player player, int rank) {
        bonuses.lend(player, rank);
        inventories.closeIfSlotsChanged(player.getUniqueId());
        messages.send(admin, Message.RANK_BONUS_GRANTED, Tags.text("player", player.getName()), formatter.tags(rank));
    }

    /**
     * Takes lent bonuses back.
     *
     * @param admin  gets the answer
     * @param player the player
     */
    public void endLoan(@NotNull Audience admin, @NotNull Player player) {
        bonuses.endLoan(player);
        inventories.closeIfSlotsChanged(player.getUniqueId());
        messages.send(admin, Message.RANK_BONUS_CLEARED, Tags.text("player", player.getName()));
    }

    private boolean isSpinning(Audience admin, PlayerProfile target) {
        if (target.isRankHidden()) {
            messages.send(admin, Message.SEASON_STILL_SPINNING);
        }
        return target.isRankHidden();
    }
}
