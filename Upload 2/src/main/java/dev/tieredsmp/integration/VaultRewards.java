package dev.tieredsmp.integration;

import dev.tieredsmp.util.PluginLog;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.Arrays;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Pays money through Vault.
 *
 * <p>Vault publishes its API only on JitPack, a service that is offline often enough to break builds. The plugin needs
 * exactly one method of it, so that method is looked up at runtime and the build does not depend on JitPack at all.
 */
final class VaultRewards implements RewardService {

    private static final String ECONOMY_CLASS = "net.milkbowl.vault.economy.Economy";

    private final Object economy;
    private final MethodHandle deposit;
    private final PluginLog log;

    private VaultRewards(Object economy, MethodHandle deposit, PluginLog log) {
        this.economy = economy;
        this.deposit = deposit;
        this.log = log;
    }

    /**
     * Connects to the economy that is registered in Vault.
     *
     * @param vault the Vault plugin
     * @param log   the logger
     * @return the service, or empty if there is no economy plugin
     */
    static @NotNull Optional<RewardService> connect(@NotNull Plugin vault, @NotNull PluginLog log) {
        try {
            Class<?> economyType = Class.forName(ECONOMY_CLASS, true, vault.getClass().getClassLoader());
            Object economy = Bukkit.getServicesManager().load(economyType);
            if (economy == null) {
                return Optional.empty();
            }
            // Economy#depositPlayer(OfflinePlayer, double)
            MethodHandle deposit = MethodHandles.publicLookup().unreflect(
                    economyType.getMethod("depositPlayer", OfflinePlayer.class, double.class));
            return Optional.of(new VaultRewards(economy, deposit, log));
        } catch (ReflectiveOperationException incompatible) {
            log.warn("This version of Vault is not supported, rewards are switched off: " + incompatible);
            return Optional.empty();
        }
    }

    @Override
    public void pay(@NotNull Player player, double amount) {
        if (amount <= 0.0) {
            return;
        }
        try {
            deposit.invokeWithArguments(Arrays.asList(economy, player, amount));
            log.debug(() -> "Paid " + amount + " to " + player.getName());
        } catch (Throwable failed) {
            log.error("The economy plugin could not pay " + amount + " to " + player.getName(), failed);
        }
    }
}
