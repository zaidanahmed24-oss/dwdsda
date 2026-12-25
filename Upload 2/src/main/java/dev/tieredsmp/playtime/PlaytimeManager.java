package dev.tieredsmp.playtime;

import dev.tieredsmp.config.ConfigManager;
import dev.tieredsmp.message.Message;
import dev.tieredsmp.message.MessageService;
import dev.tieredsmp.message.Tags;
import dev.tieredsmp.player.PlayerProfile;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Calculates and formats playtime.
 *
 * <p>There is no counter that runs every second. A profile remembers when the session started, so the playtime is only
 * calculated when somebody wants to see it or when it is saved.
 */
public final class PlaytimeManager {

    private static final long MILLIS_PER_TICK = 50L;

    private final ConfigManager config;
    private final MessageService messages;

    /**
     * Creates the manager.
     *
     * @param config   the settings
     * @param messages provides the names of time units
     */
    public PlaytimeManager(@NotNull ConfigManager config, @NotNull MessageService messages) {
        this.config = config;
        this.messages = messages;
    }

    /**
     * Takes over the time that Minecraft counted before the plugin was installed. Only used for players the plugin has
     * never seen before.
     *
     * @param player  the player
     * @param profile the player's new profile
     */
    public void importMinecraftTime(@NotNull Player player, @NotNull PlayerProfile profile) {
        if (config.current().playtime().importMinecraftStatistic()) {
            // Despite its name the statistic counts ticks.
            profile.importPlaytime(player.getStatistic(Statistic.PLAY_ONE_MINUTE) * MILLIS_PER_TICK);
        }
    }

    /**
     * Returns the total playtime including the current session.
     *
     * @param profile the player
     * @return the playtime
     */
    public @NotNull Duration total(@NotNull PlayerProfile profile) {
        return Duration.ofMillis(profile.playtimeMillis(System.currentTimeMillis()));
    }

    /**
     * Creates the placeholders {@code <hours>}, {@code <minutes>} and {@code <seconds>}. Hours are not split into days.
     *
     * @param time the playtime
     * @return the placeholders
     */
    public @NotNull TagResolver parts(@NotNull Duration time) {
        return TagResolver.resolver(Tags.text("hours", time.toHours()), Tags.text("minutes", time.toMinutesPart()),
                Tags.text("seconds", time.toSecondsPart()));
    }

    /**
     * Writes a time span in short form, for example {@code 3d 4h 12m}.
     *
     * @param time the time span
     * @return the text with the three largest units
     */
    public @NotNull String format(@NotNull Duration time) {
        long[] amounts = {time.toDaysPart(), time.toHoursPart(), time.toMinutesPart(), time.toSecondsPart()};
        Message[] units = {Message.LABEL_DAYS, Message.LABEL_HOURS, Message.LABEL_MINUTES, Message.LABEL_SECONDS};
        StringBuilder text = new StringBuilder();
        int written = 0;
        for (int i = 0; i < amounts.length && written < 3; i++) {
            boolean isLast = i == amounts.length - 1;
            if (amounts[i] > 0 || isLast && written == 0) {
                text.append(written == 0 ? "" : " ").append(amounts[i]).append(messages.raw(units[i]));
                written++;
            }
        }
        return text.toString();
    }

    /**
     * Writes how long ago something happened.
     *
     * @param timestamp the time in epoch milliseconds, 0 for never
     * @return for example {@code 2h 5m ago}
     */
    public @NotNull String formatAgo(long timestamp) {
        if (timestamp <= 0L) {
            return messages.raw(Message.LABEL_NEVER);
        }
        long seconds = TimeUnit.MILLISECONDS.toSeconds(Math.max(0L, System.currentTimeMillis() - timestamp));
        return messages.raw(Message.LABEL_AGO).replace("<time>", format(Duration.ofSeconds(seconds)));
    }
}
