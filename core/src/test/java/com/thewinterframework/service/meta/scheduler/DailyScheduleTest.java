package com.thewinterframework.service.meta.scheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class DailyScheduleTest {

    private static final @NotNull Instant START = Instant.parse("2026-12-23T11:59:30.900Z");

    @Test
    void runsOncePerDayWhateverTheCheckInterval() {
        for (final var interval : List.of(250L, 1000L, 1053L, 2500L)) {
            assertEquals(
                    3,
                    runs(LocalTime.NOON, ZoneOffset.UTC, START, Duration.ofMillis(interval), Duration.ofDays(3)),
                    "interval " + interval);
        }
    }

    @Test
    void aCheckAfterMidnightStillRunsTheTaskOfTheDayBefore() {
        final var schedule =
                new DailySchedule(List.of(LocalTime.of(23, 59, 59)), Instant.parse("2026-12-23T23:59:58Z"));

        assertTrue(schedule.isDue(Instant.parse("2026-12-24T00:00:01Z"), ZoneOffset.UTC));
        assertFalse(schedule.isDue(Instant.parse("2026-12-24T00:00:02Z"), ZoneOffset.UTC));
    }

    @Test
    void doesNotRunForATimeBeforeTheStart() {
        final var schedule = new DailySchedule(List.of(LocalTime.of(11, 0)), START);

        assertFalse(schedule.isDue(START.plusSeconds(1), ZoneOffset.UTC));
    }

    @Test
    void runsOnceOnDaysWhenTheClockChanges() {
        final var madrid = ZoneId.of("Europe/Madrid");
        for (final var day : List.of("2026-03-28T23:30:00Z", "2026-10-24T22:30:00Z")) {
            assertEquals(
                    1,
                    runs(LocalTime.of(2, 30), madrid, Instant.parse(day), Duration.ofSeconds(1), Duration.ofHours(8)));
        }
    }

    private static int runs(
            final @NotNull LocalTime time,
            final @NotNull ZoneId zone,
            final @NotNull Instant start,
            final @NotNull Duration interval,
            final @NotNull Duration length) {
        final var schedule = new DailySchedule(List.of(time), start);
        var runs = 0;
        for (var now = start; now.isBefore(start.plus(length)); now = now.plus(interval)) {
            if (schedule.isDue(now, zone)) {
                runs++;
            }
        }
        return runs;
    }
}
