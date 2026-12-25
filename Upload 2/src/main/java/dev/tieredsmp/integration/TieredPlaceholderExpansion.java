package dev.tieredsmp.integration;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Connects the {@link PlaceholderResolver} with PlaceholderAPI.
 *
 * <p>This class must only be loaded while PlaceholderAPI is installed.
 */
final class TieredPlaceholderExpansion extends PlaceholderExpansion {

    private final PlaceholderResolver resolver;
    private final String version;

    TieredPlaceholderExpansion(@NotNull PlaceholderResolver resolver, @NotNull String version) {
        this.resolver = resolver;
        this.version = version;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "tieredsmp";
    }

    @Override
    public @NotNull String getAuthor() {
        return "TieredSMP";
    }

    @Override
    public @NotNull String getVersion() {
        return version;
    }

    /** Keeps the placeholders when PlaceholderAPI itself is reloaded. */
    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(@Nullable OfflinePlayer player, @NotNull String params) {
        return resolver.resolve(player == null ? null : player.getUniqueId(), params);
    }
}
