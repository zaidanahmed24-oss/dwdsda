package dev.tieredsmp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import dev.tieredsmp.api.RankChangeCause;
import dev.tieredsmp.config.settings.PluginConfig;
import dev.tieredsmp.player.PlayerProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Starts the complete plugin on a simulated server with a real SQLite database. */
public abstract class PluginTest {

    protected ServerMock server;
    protected TieredSMPPlugin plugin;

    @BeforeEach
    void startServer() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(TieredSMPPlugin.class);
        assertTrue(plugin.isEnabled(), "the plugin did not start");
    }

    @AfterEach
    void stopServer() {
        int errors = services().log().errorCount();
        MockBukkit.unmock();
        assertEquals(0, errors, "the plugin logged errors, see the test output");
    }

    protected PluginServices services() {
        return plugin.services();
    }

    /** Lets a player join and waits until the player's data is loaded. */
    protected PlayerMock join(String name) {
        PlayerMock player = server.addPlayer(name);
        waitUntil(() -> services().profiles().of(player).isPresent());
        return player;
    }

    protected List<PlayerMock> join(int count) {
        List<PlayerMock> players = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            players.add(join("Player" + i));
        }
        return players;
    }

    protected PlayerProfile profile(Player player) {
        return services().profiles().of(player).orElseThrow();
    }

    protected int rank(Player player) {
        return profile(player).rank();
    }

    protected static double maxHealth(Player player) {
        return player.getAttribute(Attribute.MAX_HEALTH).getValue();
    }

    /** Changes a setting in config.yml, the same way the menus do it. */
    protected void set(String path, Object value) {
        CompletableFuture<PluginConfig> saved = services().config().edit(document -> document.set(path, value));
        waitUntil(saved::isDone);
        saved.join();
    }

    /** Gives a player a rank without any animation. */
    protected void giveRank(Player player, int rank) {
        services().ranks().assign(profile(player), rank, RankChangeCause.ADMIN);
    }

    /** Removes all chat messages of a player and returns them as plain text, one line each. */
    protected static String chat(PlayerMock player) {
        StringBuilder text = new StringBuilder();
        for (Component line = player.nextComponentMessage(); line != null; line = player.nextComponentMessage()) {
            text.append(PlainTextComponentSerializer.plainText().serialize(line)).append('\n');
        }
        return text.toString();
    }

    /** Runs a command as the console and waits for everything it started in the background. */
    protected void console(String command) {
        server.dispatchCommand(server.getConsoleSender(), command);
        settle();
    }

    /** Waits until the database has nothing left to do and its results have arrived. */
    protected void settle() {
        // The database works through its tasks in order. Results may start new tasks, so one round is not enough.
        for (int round = 0; round < 3; round++) {
            CompletableFuture<?> lastTask = services().profiles().lookup("-");
            waitUntil(lastTask::isDone);
        }
        ticks(2);
    }

    protected void ticks(int count) {
        server.getScheduler().performTicks(count);
    }

    /** Moves the server forward until something has happened. */
    protected void waitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                fail("waited too long");
            }
            server.getScheduler().performOneTick();
            try {
                Thread.sleep(2);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                fail("interrupted");
            }
        }
    }
}
