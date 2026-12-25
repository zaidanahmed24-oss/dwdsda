package dev.tieredsmp.integration;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Pays money to players. Without an economy plugin nothing happens. */
@FunctionalInterface
public interface RewardService {

    /** Used while no economy is available. */
    RewardService NONE = (player, amount) -> { };

    /**
     * Pays a reward.
     *
     * @param player who gets the money
     * @param amount how much, nothing happens for 0
     */
    void pay(@NotNull Player player, double amount);
}
