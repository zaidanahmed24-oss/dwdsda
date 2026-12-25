package dev.tieredsmp.player;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/**
 * Everything the plugin knows about one player while the player's data is loaded.
 *
 * <p>Profiles are only changed on the main thread. The fields are {@code volatile} because placeholders may be read
 * from other threads, for example by a scoreboard plugin.
 */
public final class PlayerProfile {

    private static final int NO_RANK = 0;

    private final UUID uniqueId;
    private final long firstSeen;
    private volatile String name;
    private volatile int rank;
    private volatile int bestRank;
    private volatile long lastRankChange;
    private volatile int totalSwaps;
    private volatile int ranksStolen;
    private volatile int ranksLost;
    private volatile int kills;
    private volatile int deaths;
    private volatile int preferences;
    private volatile long lastSeen;

    /** Playtime of all finished sessions. */
    private volatile long storedPlaytime;
    /** Start of the current session, 0 while the player is offline. */
    private volatile long sessionStart;

    /** True while the slot machine has not shown the new rank yet. Never stored. */
    private volatile boolean rankHidden;
    /** Part of an XP point that is still owed, so small orbs count towards the bonus too. Never stored. */
    private double experienceRemainder;
    /** Last time something needed this profile. Never stored. */
    private volatile long lastUsed;
    /** True until the end of the player's first session. Never stored. */
    private boolean firstVisit;
    private boolean changed;

    /**
     * Creates a profile from stored data.
     *
     * @param data the database row
     */
    public PlayerProfile(@NotNull PlayerRecord data) {
        this.uniqueId = data.uniqueId();
        this.name = data.name();
        this.rank = data.rank();
        this.storedPlaytime = data.playtimeMillis();
        this.kills = data.kills();
        this.deaths = data.deaths();
        this.totalSwaps = data.totalSwaps();
        this.ranksStolen = data.ranksStolen();
        this.ranksLost = data.ranksLost();
        this.bestRank = data.bestRank();
        this.lastRankChange = data.lastRankChange();
        this.preferences = data.preferences();
        this.firstSeen = data.firstSeen();
        this.lastSeen = data.lastSeen();
    }

    /**
     * Creates a profile for a player who has never been here before.
     *
     * @param uniqueId the player
     * @param name     the player's name
     * @param now      the current time
     * @return the new profile
     */
    public static @NotNull PlayerProfile createNew(@NotNull UUID uniqueId, @NotNull String name, long now) {
        PlayerProfile profile = new PlayerProfile(new PlayerRecord(uniqueId, name, NO_RANK, 0L, 0, 0, 0, 0, 0, NO_RANK,
                0L, PlayerPreference.ALL, now, now));
        profile.firstVisit = true;
        profile.changed = true;
        return profile;
    }

    /**
     * Copies the current state for the database.
     *
     * @param now the current time, needed to include the running session
     * @return the database row
     */
    public @NotNull PlayerRecord toRecord(long now) {
        return new PlayerRecord(uniqueId, name, rank, playtimeMillis(now), kills, deaths, totalSwaps, ranksStolen,
                ranksLost, bestRank, lastRankChange, preferences, firstSeen, isOnline() ? now : lastSeen);
    }

    /**
     * Returns the player's id.
     *
     * @return the id, which stays the same when the player changes the name
     */
    public @NotNull UUID uniqueId() {
        return uniqueId;
    }

    /**
     * Returns the player's name.
     *
     * @return the name the player joined with last
     */
    public @NotNull String name() {
        return name;
    }

    /**
     * Returns the rank.
     *
     * @return the rank, or 0 if the player has none
     */
    public int rank() {
        return rank;
    }

    /**
     * Checks whether the player has a rank, special or not.
     *
     * @return {@code true} if the player has one
     */
    public boolean hasRank() {
        return rank != NO_RANK;
    }

    /**
     * Returns the rank other parts of the game may know about. While the slot machine is still spinning the new rank
     * is a secret, so neither bonuses nor scoreboards may use it.
     *
     * @return the rank, or 0 if there is none or it is still a secret
     */
    public int visibleRank() {
        return rankHidden ? NO_RANK : rank;
    }

    /**
     * Checks whether the slot machine still keeps the rank secret.
     *
     * @return {@code true} until the last reel has stopped
     */
    public boolean isRankHidden() {
        return rankHidden;
    }

    /**
     * Keeps the rank secret or makes it known.
     *
     * @param hidden {@code true} while the slot machine is running
     */
    public void setRankHidden(boolean hidden) {
        this.rankHidden = hidden;
    }

    /**
     * Changes the rank. Only the rank manager may call this, because it keeps every rank unique.
     *
     * @param newRank the new rank, 0 for none
     * @param now     the current time
     */
    public void changeRank(int newRank, long now) {
        this.rank = newRank;
        this.lastRankChange = now;
        if (newRank != NO_RANK && (bestRank == NO_RANK || newRank < bestRank)) {
            this.bestRank = newRank;
        }
        this.changed = true;
    }

    /**
     * Counts a rank swap after a kill.
     *
     * @param gotBetterRank whether this player got the better rank
     */
    public void countSwap(boolean gotBetterRank) {
        this.totalSwaps++;
        if (gotBetterRank) {
            this.ranksStolen++;
        } else {
            this.ranksLost++;
        }
        this.changed = true;
    }

    /**
     * Counts a player this player has killed.
     */
    public void countKill() {
        this.kills++;
        this.changed = true;
    }

    /**
     * Counts a death of any kind.
     */
    public void countDeath() {
        this.deaths++;
        this.changed = true;
    }

    /**
     * Marks the start of a session.
     *
     * @param currentName the name the player joined with
     * @param now         the current time
     */
    public void startSession(@NotNull String currentName, long now) {
        this.name = currentName;
        this.sessionStart = now;
        this.lastSeen = now;
        this.changed = true;
    }

    /**
     * Marks the end of a session and adds its length to the playtime.
     *
     * @param now the current time
     */
    public void endSession(long now) {
        this.storedPlaytime = playtimeMillis(now);
        this.sessionStart = 0L;
        this.lastSeen = now;
        this.rankHidden = false;
        this.firstVisit = false;
        this.changed = true;
    }

    /**
     * Checks whether the player is here for the first time since the plugin was installed.
     *
     * @return {@code true} until the player leaves
     */
    public boolean isFirstVisit() {
        return firstVisit;
    }

    /**
     * Sets the playtime from before the plugin was installed.
     *
     * @param millis the time in milliseconds
     */
    public void importPlaytime(long millis) {
        this.storedPlaytime = Math.max(storedPlaytime, millis);
        this.changed = true;
    }

    /**
     * Checks whether the player has a running session.
     *
     * @return {@code true} while the player is on the server
     */
    public boolean isOnline() {
        return sessionStart != 0L;
    }

    /**
     * Calculates the total playtime including the running session.
     *
     * @param now the current time
     * @return the time in milliseconds
     */
    public long playtimeMillis(long now) {
        long start = sessionStart;
        // A clock that is set back must not take playtime away.
        return storedPlaytime + (start == 0L ? 0L : Math.max(0L, now - start));
    }

    /**
     * Checks a personal setting.
     *
     * @param preference the setting
     * @return {@code true} if it is switched on
     */
    public boolean wants(@NotNull PlayerPreference preference) {
        return (preferences & preference.bit()) != 0;
    }

    /**
     * Switches a personal setting.
     *
     * @param preference the setting
     */
    public void toggle(@NotNull PlayerPreference preference) {
        this.preferences ^= preference.bit();
        this.changed = true;
    }

    /**
     * Applies an XP factor without losing fractions. An orb worth 1 XP with 5% bonus gives 1 XP nineteen times and
     * 2 XP the twentieth time.
     *
     * @param amount     the XP of the orb
     * @param multiplier the factor
     * @return the XP to give
     */
    public int applyExperienceBonus(int amount, double multiplier) {
        double exact = amount * multiplier + experienceRemainder;
        // The tiny addition hides rounding errors such as 1.9999999999.
        int whole = (int) Math.floor(exact + 1.0e-9);
        this.experienceRemainder = Math.max(0.0, exact - whole);
        return whole;
    }

    /**
     * Returns the best rank the player has ever held.
     *
     * @return the rank, 0 if the player never had one
     */
    public int bestRank() {
        return bestRank;
    }

    /**
     * Returns when the rank changed last.
     *
     * @return the time in epoch milliseconds, 0 for never
     */
    public long lastRankChange() {
        return lastRankChange;
    }

    /**
     * Counts all rank swaps after kills.
     *
     * @return the number of swaps
     */
    public int totalSwaps() {
        return totalSwaps;
    }

    /**
     * Counts the swaps that gave the player a better rank.
     *
     * @return the number of swaps
     */
    public int ranksStolen() {
        return ranksStolen;
    }

    /**
     * Counts the swaps that gave the player a worse rank.
     *
     * @return the number of swaps
     */
    public int ranksLost() {
        return ranksLost;
    }

    /**
     * Counts killed players.
     *
     * @return the number of kills
     */
    public int kills() {
        return kills;
    }

    /**
     * Counts deaths.
     *
     * @return the number of deaths
     */
    public int deaths() {
        return deaths;
    }

    /**
     * Returns when the plugin saw the player for the first time.
     *
     * @return the time in epoch milliseconds
     */
    public long firstSeen() {
        return firstSeen;
    }

    /**
     * Returns when the player was last on the server.
     *
     * @return the time in epoch milliseconds
     */
    public long lastSeen() {
        return lastSeen;
    }

    /**
     * Checks whether there is anything to save. The playtime of online players always changes.
     *
     * @return {@code true} if the profile differs from the database
     */
    boolean needsSave() {
        return changed || isOnline();
    }

    void markSaved() {
        this.changed = false;
    }

    void markChanged() {
        this.changed = true;
    }

    void markUsed(long now) {
        this.lastUsed = now;
    }

    /**
     * Checks whether the profile can be removed from memory. Ranked players always stay loaded, because their rank has
     * to be known while they are offline.
     *
     * @param now       the current time
     * @param idleLimit time without use after which a profile is not needed any more
     * @return {@code true} if nothing is lost by removing it
     */
    boolean canBeUnloaded(long now, long idleLimit) {
        return !isOnline() && !hasRank() && !changed && now - lastUsed > idleLimit;
    }
}
