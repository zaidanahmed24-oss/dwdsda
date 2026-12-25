package dev.tieredsmp.player;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import dev.tieredsmp.util.MainThread;
import dev.tieredsmp.util.PluginLog;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Keeps player data in memory and saves it.
 *
 * <p>Loaded are all online players, everyone who has a rank and, for a few minutes, players an admin looked up. That
 * makes every rank operation a quick memory access, while the size stays limited by the number of ranks.
 */
public final class ProfileManager {

    private static final long UNLOAD_AFTER_MILLIS = TimeUnit.MINUTES.toMillis(5);
    private static final int LOGIN_TIMEOUT_SECONDS = 5;
    private static final int RETRY_AFTER_SECONDS = 15;

    private final PlayerRepository repository;
    private final Executor mainThread;
    private final PluginLog log;
    private final Map<UUID, PlayerProfile> profiles = new ConcurrentHashMap<>();
    private final List<BiConsumer<Player, PlayerProfile>> readyListeners = new ArrayList<>();

    /** Data loaded during the login. Entries of logins that never finish disappear by themselves. */
    private final Cache<UUID, Optional<PlayerRecord>> loggingIn =
            CacheBuilder.newBuilder().expireAfterWrite(Duration.ofMinutes(1)).build();

    /**
     * Creates the manager.
     *
     * @param repository stores the data
     * @param mainThread runs changes to the game
     * @param log        the logger
     */
    public ProfileManager(@NotNull PlayerRepository repository, @NotNull Executor mainThread, @NotNull PluginLog log) {
        this.repository = repository;
        this.mainThread = mainThread;
        this.log = log;
    }

    /**
     * Registers an action that runs as soon as the data of a joining player is available. Usually that is during the
     * join itself.
     *
     * @param listener receives the player and the loaded data on the main thread
     */
    public void onReady(@NotNull BiConsumer<Player, PlayerProfile> listener) {
        readyListeners.add(listener);
    }

    /**
     * Loads all ranked players. Called once while the server starts.
     *
     * @return the loaded profiles, best rank first
     */
    public @NotNull CompletableFuture<List<PlayerProfile>> loadRanked() {
        return repository.findRanked().thenApply(records -> {
            List<PlayerProfile> ranked = new ArrayList<>(records.size());
            for (PlayerRecord row : records) {
                PlayerProfile profile = new PlayerProfile(row);
                profiles.put(row.uniqueId(), profile);
                ranked.add(profile);
            }
            return ranked;
        });
    }

    /**
     * Loads the data of a player who is logging in. Called on the login thread, which may wait.
     *
     * @param uniqueId the player
     */
    public void prepareLogin(@NotNull UUID uniqueId) {
        if (profiles.containsKey(uniqueId)) {
            return;
        }
        try {
            loggingIn.put(uniqueId, repository.find(uniqueId).get(LOGIN_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        } catch (ExecutionException | TimeoutException failed) {
            // The player may still join. handleJoin loads the data again and nothing is overwritten until then.
            log.warn("The data of " + uniqueId + " was not ready during the login and is loaded after joining.");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Starts the session of a player who joined.
     *
     * @param player the player
     */
    public void handleJoin(@NotNull Player player) {
        UUID id = player.getUniqueId();
        PlayerProfile loaded = profiles.get(id);
        Optional<PlayerRecord> prepared = loggingIn.getIfPresent(id);
        loggingIn.invalidate(id);
        if (loaded != null) {
            startSession(player, loaded);
        } else if (prepared != null) {
            startSession(player, fromStorage(prepared, player));
        } else {
            loadAfterJoin(player);
        }
    }

    /** Keeps trying while the database is not reachable. Until then the player simply has no profile. */
    private void loadAfterJoin(Player player) {
        UUID id = player.getUniqueId();
        repository.find(id).whenCompleteAsync((stored, error) -> {
            // The player may have left, or left and joined again, which starts its own attempt.
            if (Bukkit.getPlayer(id) != player) {
                return;
            }
            if (error != null) {
                CompletableFuture.delayedExecutor(RETRY_AFTER_SECONDS, TimeUnit.SECONDS, mainThread)
                        .execute(() -> loadAfterJoin(player));
                return;
            }
            PlayerProfile loaded = profiles.get(id);
            startSession(player, loaded != null ? loaded : fromStorage(stored, player));
        }, mainThread);
    }

    /**
     * Ends the session of a player who left and saves the data.
     *
     * @param player the player
     */
    public void handleQuit(@NotNull Player player) {
        PlayerProfile profile = profiles.get(player.getUniqueId());
        if (profile != null && profile.isOnline()) {
            long now = System.currentTimeMillis();
            profile.endSession(now);
            profile.markUsed(now);
            save(List.of(profile));
        }
    }

    /**
     * Returns the profile of an online player.
     *
     * @param player the player
     * @return the profile, or empty while the data is still loading
     */
    public @NotNull Optional<PlayerProfile> of(@NotNull Player player) {
        return cached(player.getUniqueId()).filter(PlayerProfile::isOnline);
    }

    /**
     * Returns a profile that is already in memory.
     *
     * @param uniqueId the player
     * @return the profile, or empty if it is not loaded
     */
    public @NotNull Optional<PlayerProfile> cached(@NotNull UUID uniqueId) {
        PlayerProfile profile = profiles.get(uniqueId);
        if (profile != null) {
            profile.markUsed(System.currentTimeMillis());
        }
        return Optional.ofNullable(profile);
    }

    /**
     * Finds a player by name, online or not.
     *
     * @param name the name, upper and lower case do not matter
     * @return completes on the main thread with the profile, or empty if nobody with this name has joined. Fails if the
     *         database is not reachable.
     */
    public @NotNull CompletableFuture<Optional<PlayerProfile>> lookup(@NotNull String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null && profiles.containsKey(online.getUniqueId())) {
            return CompletableFuture.completedFuture(cached(online.getUniqueId()));
        }
        for (PlayerProfile profile : profiles.values()) {
            if (profile.name().equalsIgnoreCase(name)) {
                return CompletableFuture.completedFuture(cached(profile.uniqueId()));
            }
        }
        return MainThread.follow(mainThread, repository.findByName(name)).thenApply(found -> found.map(this::keep));
    }

    /**
     * Returns all profiles in memory.
     *
     * @return a live view of the profiles
     */
    public @NotNull Collection<PlayerProfile> loaded() {
        return profiles.values();
    }

    /**
     * Saves profiles now. Several profiles are stored together, so a rank swap can never be saved by half.
     *
     * @param changed the profiles
     * @return completes on the main thread when the data is stored
     */
    public @NotNull CompletableFuture<Void> save(@NotNull Collection<PlayerProfile> changed) {
        return track(changed, repository.save(recordsOf(changed)));
    }

    /**
     * Saves the ranks of a new season in one step.
     *
     * @param changed everyone whose rank changed
     * @return completes on the main thread when the data is stored
     */
    public @NotNull CompletableFuture<Void> saveNewSeason(@NotNull Collection<PlayerProfile> changed) {
        return track(changed, repository.replaceRanks(recordsOf(changed)));
    }

    /**
     * Saves everything that changed since the last time and removes unused profiles from memory.
     *
     * @return completes on the main thread when the data is stored
     */
    public @NotNull CompletableFuture<Void> saveChanged() {
        long now = System.currentTimeMillis();
        profiles.values().removeIf(profile -> profile.canBeUnloaded(now, UNLOAD_AFTER_MILLIS));
        return save(profiles.values().stream().filter(PlayerProfile::needsSave).toList());
    }

    /** Ends all sessions and queues the last save. Called while the plugin is stopping. */
    public void saveForShutdown() {
        long now = System.currentTimeMillis();
        List<PlayerProfile> remaining = profiles.values().stream().filter(PlayerProfile::needsSave).toList();
        for (PlayerProfile profile : remaining) {
            if (profile.isOnline()) {
                profile.endSession(now);
            }
        }
        repository.save(recordsOf(remaining));
        profiles.clear();
    }

    private void startSession(Player player, PlayerProfile profile) {
        profiles.put(profile.uniqueId(), profile);
        profile.startSession(player.getName(), System.currentTimeMillis());
        readyListeners.forEach(listener -> listener.accept(player, profile));
    }

    private static PlayerProfile fromStorage(Optional<PlayerRecord> stored, Player player) {
        return stored.map(PlayerProfile::new).orElseGet(() ->
                PlayerProfile.createNew(player.getUniqueId(), player.getName(), System.currentTimeMillis()));
    }

    /** Puts a looked-up player into memory, unless the player joined in the meantime. */
    private PlayerProfile keep(PlayerRecord found) {
        PlayerProfile profile = profiles.computeIfAbsent(found.uniqueId(), id -> new PlayerProfile(found));
        profile.markUsed(System.currentTimeMillis());
        return profile;
    }

    private static List<PlayerRecord> recordsOf(Collection<PlayerProfile> changed) {
        long now = System.currentTimeMillis();
        List<PlayerRecord> records = new ArrayList<>(changed.size());
        for (PlayerProfile profile : changed) {
            records.add(profile.toRecord(now));
            profile.markSaved();
        }
        return records;
    }

    /** If the database is not reachable, the profiles are marked again and the next automatic save retries. */
    private CompletableFuture<Void> track(Collection<PlayerProfile> changed, CompletableFuture<Void> saving) {
        List<PlayerProfile> affected = List.copyOf(changed);
        return saving.whenCompleteAsync((done, error) -> {
            if (error != null) {
                affected.forEach(PlayerProfile::markChanged);
            }
        }, mainThread);
    }
}
