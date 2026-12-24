package com.thewinterframework.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.thewinterframework.utils.TimeUnit;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class TestSchedulerTest {
    private final @NotNull TestScheduler scheduler = new TestScheduler();
    private final @NotNull List<String> events = new ArrayList<>();

    @Test
    void runsTasksWhenTheyAreDue() {
        scheduler.runDelayedSync(() -> events.add("late"), 40, TimeUnit.TICKS);
        scheduler.runDelayedAsync(() -> events.add("early"), 1, TimeUnit.SECONDS);
        scheduler.runSync(() -> scheduler.runAsync(() -> events.add("now")));

        scheduler.advance(Duration.ZERO);
        assertEquals(List.of("now"), events);
        scheduler.advance(Duration.ofSeconds(2));
        assertEquals(List.of("now", "early", "late"), events);
        assertEquals(0, scheduler.pending());
    }

    @Test
    void aRepeatingTaskCanCancelItself() {
        final var id = new int[1];
        id[0] = scheduler.runAtFixedRateSync(
                () -> {
                    events.add("run");
                    if (events.size() == 2) {
                        scheduler.cancelTask(id[0]);
                    }
                },
                0,
                0,
                TimeUnit.TICKS);

        scheduler.advance(Duration.ofSeconds(1));

        assertEquals(List.of("run", "run"), events);
    }

    @Test
    void failuresReachTheTest() {
        scheduler.runSync(() -> {
            throw new IllegalStateException("broken");
        });

        assertThrows(IllegalStateException.class, () -> scheduler.advance(Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> scheduler.advance(Duration.ofSeconds(-1)));
    }
}
