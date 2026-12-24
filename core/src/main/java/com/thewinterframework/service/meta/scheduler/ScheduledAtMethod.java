package com.thewinterframework.service.meta.scheduler;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.utils.TimeUnit;
import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import org.jetbrains.annotations.NotNull;

public record ScheduledAtMethod(
        @NotNull Class<?> service,
        @NotNull AnnotatedMethodHandle<?> method,
        @NotNull List<ScheduledAtTime> schedules) implements SchedulerMethod {

    public record ScheduledAtTime(
            @NotNull String hour,
            @NotNull String minute,
            @NotNull String second,
            @NotNull String async) {}

    @Override
    public int schedule(final @NotNull WinterPlugin plugin) {
        final var scheduler = plugin.getScheduler();
        final var expressionResolver = plugin.getExpressionResolver();

        var shouldBeAsync = false;
        for (final var schedule : schedules) {
            final var asyncParsed = expressionResolver.resolve(schedule.async, Boolean.class);
            if (asyncParsed != null && asyncParsed) {
                shouldBeAsync = true;
                break;
            }
        }

        final var times = schedules.stream()
                .map(schedule -> {
                    final var hourParsed = expressionResolver.resolveRequired(schedule.hour, Integer.class);
                    final var minuteParsed = expressionResolver.resolve(schedule.minute, Integer.class);
                    final var secondParsed = expressionResolver.resolve(schedule.second, Integer.class);

                    return LocalTime.of(
                            hourParsed,
                            minuteParsed != null ? minuteParsed : 0,
                            secondParsed != null ? secondParsed : 0);
                })
                .toList();

        final var schedule = new DailySchedule(times, Instant.now());
        final Runnable task = () -> {
            if (!schedule.isDue(Instant.now(), plugin.getZoneId())) {
                return;
            }

            try {
                method.invoke(service, plugin.getInjector());
            } catch (final Throwable e) {
                plugin.getSLF4JLogger().error("Error while executing scheduled task", e);
            }
        };

        if (shouldBeAsync) {
            return scheduler.runAtFixedRateAsync(task, 0, 1, TimeUnit.SECONDS);
        } else {
            return scheduler.runAtFixedRateSync(task, 0, 1, TimeUnit.SECONDS);
        }
    }
}
