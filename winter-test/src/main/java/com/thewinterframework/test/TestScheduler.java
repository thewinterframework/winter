package com.thewinterframework.test;

import com.thewinterframework.scheduler.PluginScheduler;
import com.thewinterframework.utils.TimeUnit;
import java.time.Duration;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A scheduler without real time. Tasks, synchronous or not, run in {@link #advance(Duration)}, on the thread that calls
 * it and in the order in which they are due. An exception from a task reaches the test.
 *
 * <p>{@link #getSync(Supplier)}, {@link #ensureSync(Runnable)} and the main thread executor run at once, as they do on
 * the main thread of a server.
 */
public final class TestScheduler implements PluginScheduler {
    /** Servers do not repeat a task more than once per tick. */
    private static final @NotNull Duration SHORTEST_INTERVAL = TimeUnit.TICKS.getDuration();

    private final @NotNull PriorityQueue<Task> tasks =
            new PriorityQueue<>(Comparator.comparing(Task::due).thenComparingInt(Task::id));
    private @NotNull Duration now = Duration.ZERO;
    private int lastId;

    TestScheduler() {}

    /**
     * Moves time forward and runs every task that becomes due, including those that other tasks add.
     *
     * @param duration how much time passes; {@link Duration#ZERO} runs the tasks that are already due
     */
    public void advance(final @NotNull Duration duration) {
        if (duration.isNegative()) {
            throw new IllegalArgumentException("Time cannot go back: " + duration);
        }
        final Duration end;
        synchronized (this) {
            end = now.plus(duration);
        }
        for (var task = nextUntil(end); task != null; task = nextUntil(end)) {
            task.action().run();
        }
    }

    /**
     * Returns how many tasks are waiting. A repeating task counts as one.
     *
     * @return the number of tasks
     */
    public synchronized int pending() {
        return tasks.size();
    }

    private synchronized @Nullable Task nextUntil(final @NotNull Duration end) {
        final var task = tasks.peek();
        if (task == null || task.due().compareTo(end) > 0) {
            now = end;
            return null;
        }
        tasks.remove();
        now = task.due();
        if (task.interval() != null) {
            // Added before it runs, so that the task can cancel itself.
            tasks.add(new Task(task.id(), now.plus(task.interval()), task.interval(), task.action()));
        }
        return task;
    }

    private synchronized int schedule(
            final @NotNull Runnable action, final @NotNull Duration delay, final @Nullable Duration interval) {
        final var id = ++lastId;
        tasks.add(new Task(id, now.plus(delay.isNegative() ? Duration.ZERO : delay), interval, action));
        return id;
    }

    private int repeat(
            final @NotNull Runnable action, final long delay, final long interval, final @NotNull TimeUnit unit) {
        final var period = duration(interval, unit);
        return schedule(
                action, duration(delay, unit), period.compareTo(SHORTEST_INTERVAL) < 0 ? SHORTEST_INTERVAL : period);
    }

    private static @NotNull Duration duration(final long amount, final @NotNull TimeUnit unit) {
        return unit.getDuration().multipliedBy(amount);
    }

    @Override
    public @NotNull Executor getMainThreadExecutor() {
        return Runnable::run;
    }

    @Override
    public synchronized void cancelAllTasks() {
        tasks.clear();
    }

    @Override
    public synchronized void cancelTask(final int taskId) {
        tasks.removeIf(task -> task.id() == taskId);
    }

    @Override
    public int runAsync(final @NotNull Runnable runnable) {
        return schedule(runnable, Duration.ZERO, null);
    }

    @Override
    public int runSync(final @NotNull Runnable runnable) {
        return schedule(runnable, Duration.ZERO, null);
    }

    @Override
    public int runAtFixedRateAsync(
            final @NotNull Runnable runnable,
            final long initialDelay,
            final long interval,
            final @NotNull TimeUnit unit) {
        return repeat(runnable, initialDelay, interval, unit);
    }

    @Override
    public int runAtFixedRateSync(
            final @NotNull Runnable runnable,
            final long initialDelay,
            final long interval,
            final @NotNull TimeUnit unit) {
        return repeat(runnable, initialDelay, interval, unit);
    }

    @Override
    public int runDelayedAsync(final @NotNull Runnable runnable, final long delay, final @NotNull TimeUnit unit) {
        return schedule(runnable, duration(delay, unit), null);
    }

    @Override
    public int runDelayedSync(final @NotNull Runnable runnable, final long delay, final @NotNull TimeUnit unit) {
        return schedule(runnable, duration(delay, unit), null);
    }

    @Override
    public void ensureSync(final @NotNull Runnable runnable) {
        runnable.run();
    }

    @Override
    public <T> @NotNull CompletableFuture<T> getSync(final @NotNull Supplier<T> supplier) {
        try {
            return CompletableFuture.completedFuture(supplier.get());
        } catch (final RuntimeException exception) {
            return CompletableFuture.failedFuture(exception);
        }
    }

    private record Task(
            int id,
            @NotNull Duration due,
            @Nullable Duration interval,
            @NotNull Runnable action) {}
}
