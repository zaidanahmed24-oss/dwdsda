package dev.tieredsmp.player;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;

/**
 * One row of the {@code players} table. It never changes, so it can be handed to the database thread safely.
 *
 * @param uniqueId       the player
 * @param name           last known name
 * @param rank           the rank, 0 for none
 * @param playtimeMillis total playtime
 * @param kills          players killed
 * @param deaths         number of deaths
 * @param totalSwaps     rank swaps the player took part in
 * @param ranksStolen    swaps that gave the player a better rank
 * @param ranksLost      swaps that gave the player a worse rank
 * @param bestRank       best rank ever held, 0 for none
 * @param lastRankChange time of the last rank change, 0 for never
 * @param preferences    the player's personal settings, see {@link PlayerPreference}
 * @param firstSeen      time of the first visit
 * @param lastSeen       time of the last visit
 */
public record PlayerRecord(@NotNull UUID uniqueId, @NotNull String name, int rank, long playtimeMillis, int kills,
                           int deaths, int totalSwaps, int ranksStolen, int ranksLost, int bestRank,
                           long lastRankChange, int preferences, long firstSeen, long lastSeen) {
}
