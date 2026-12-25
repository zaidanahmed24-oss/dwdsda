package dev.tieredsmp.util;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** Runs tasks on the server's main thread, which is the only thread that may change the game. */
public final class MainThread implements Executor {

    private final Plugin plugin;

    /**
     * Creates the executor.
     *
     * @param plugin owner of the scheduled tasks
     */
    public MainThread(@NotNull Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Runs a task at once if this already is the main thread, otherwise with the next tick. After the plugin was
     * disabled nothing is run any more.
     *
     * @param task the task
     */
    @Override
    public void execute(@NotNull Runnable task) {
        if (Bukkit.isPrimaryThread()) {
            task.run();
        } else if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, task);
        }
    }

    /**
     * Moves a result to another thread. Unlike the methods of {@link CompletableFuture} this also covers errors, which
     * normally arrive on the thread they happened on.
     *
     * @param executor where the returned future completes
     * @param source   the original future
     * @param <T>      type of the result
     * @return a future with the same outcome
     */
    public static <T> @NotNull CompletableFuture<T> follow(@NotNull Executor executor,
                                                           @NotNull CompletableFuture<T> source) {
        CompletableFuture<T> result = new CompletableFuture<>();
        source.whenCompleteAsync((value, error) -> {
            if (error != null) {
                result.completeExceptionally(error);
            } else {
                result.complete(value);
            }
        }, executor);
        return result;
    }
}
