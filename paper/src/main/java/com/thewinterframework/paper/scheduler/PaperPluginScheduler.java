package com.thewinterframework.paper.scheduler;

import com.thewinterframework.scheduler.PluginScheduler;
import com.thewinterframework.utils.TimeUnit;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

public class PaperPluginScheduler implements PluginScheduler {

    private final @NotNull JavaPlugin plugin;

    public PaperPluginScheduler(final @NotNull JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull Executor getMainThreadExecutor() {
        return Bukkit.getScheduler().getMainThreadExecutor(plugin);
    }

    @Override
    public void cancelAllTasks() {
        Bukkit.getScheduler().cancelTasks(plugin);
    }

    @Override
    public void cancelTask(final int taskId) {
        Bukkit.getScheduler().cancelTask(taskId);
    }

    @Override
    public int runAsync(final @NotNull Runnable runnable) {
        return Bukkit.getScheduler().runTaskAsynchronously(plugin, runnable).getTaskId();
    }

    @Override
    public int runSync(final @NotNull Runnable runnable) {
        return Bukkit.getScheduler().runTask(plugin, runnable).getTaskId();
    }

    @Override
    public int runAtFixedRateAsync(
            final @NotNull Runnable runnable,
            final long initialDelay,
            final long intervalTicks,
            final @NotNull TimeUnit unit) {
        return Bukkit.getScheduler()
                .runTaskTimerAsynchronously(plugin, runnable, unit.toTicks(initialDelay), unit.toTicks(intervalTicks))
                .getTaskId();
    }

    @Override
    public int runAtFixedRateSync(
            final @NotNull Runnable runnable,
            final long initialDelay,
            final long intervalTicks,
            final @NotNull TimeUnit unit) {
        return Bukkit.getScheduler()
                .runTaskTimer(plugin, runnable, unit.toTicks(initialDelay), unit.toTicks(intervalTicks))
                .getTaskId();
    }

    @Override
    public int runDelayedAsync(final @NotNull Runnable runnable, final long delayTicks, final @NotNull TimeUnit unit) {
        return Bukkit.getScheduler()
                .runTaskLaterAsynchronously(plugin, runnable, unit.toTicks(delayTicks))
                .getTaskId();
    }

    @Override
    public int runDelayedSync(final @NotNull Runnable runnable, final long delayTicks, final @NotNull TimeUnit unit) {
        return Bukkit.getScheduler()
                .runTaskLater(plugin, runnable, unit.toTicks(delayTicks))
                .getTaskId();
    }

    @Override
    public void ensureSync(final @NotNull Runnable runnable) {
        if (Bukkit.isPrimaryThread()) {
            runnable.run();
        } else {
            runSync(runnable);
        }
    }

    @Override
    public <T> @NotNull CompletableFuture<T> getSync(final @NotNull Supplier<T> supplier) {
        final var future = new CompletableFuture<T>();
        final Runnable task = () -> {
            try {
                future.complete(supplier.get());
            } catch (final Throwable failure) {
                future.completeExceptionally(failure);
            }
        };
        try {
            if (Bukkit.isPrimaryThread()) {
                task.run();
            } else {
                runSync(task);
            }
        } catch (final Throwable failure) {
            future.completeExceptionally(failure);
        }
        return future;
    }
}
