package com.thewinterframework.service.meta.scheduler;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * Decides when a daily task is due. It looks at the whole interval since the last check instead of the current second,
 * so a delayed check neither misses nor repeats a run.
 */
final class DailySchedule {

    private final @NotNull List<LocalTime> times;
    private @NotNull Instant lastCheck;

    DailySchedule(final @NotNull List<@NotNull LocalTime> times, final @NotNull Instant start) {
        this.times = List.copyOf(times);
        this.lastCheck = start;
    }

    /**
     * Checks whether any time was reached since the previous call.
     *
     * @param now the current instant
     * @param zone the time zone of the schedule
     * @return whether the task is due
     */
    synchronized boolean isDue(final @NotNull Instant now, final @NotNull ZoneId zone) {
        final var previous = lastCheck;
        lastCheck = now;
        return times.stream().anyMatch(time -> {
            final var today = now.atZone(zone).toLocalDate();
            var occurrence = today.atTime(time).atZone(zone).toInstant();
            if (occurrence.isAfter(now)) {
                occurrence = today.minusDays(1).atTime(time).atZone(zone).toInstant();
            }
            return occurrence.isAfter(previous);
        });
    }
}
