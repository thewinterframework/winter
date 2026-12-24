package com.thewinterframework.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class FailureLoggerTest {
    private final @NotNull FailureLogger logger = new FailureLogger(FailureLoggerTest.class);

    @Test
    void keepsTheFirstError() {
        logger.asLogger().warn("not an error");
        assertNull(logger.failure());

        logger.asLogger().error("Module {} depends on {}", "A", "B");
        logger.asLogger().error("later");
        assertEquals(
                "Module A depends on B",
                Objects.requireNonNull(logger.failure()).getMessage());

        logger.forgetFailure();
        logger.asLogger().error("plain");
        assertEquals("plain", Objects.requireNonNull(logger.failure()).getMessage());
    }

    @Test
    void prefersTheLoggedException() {
        final var cause = new IllegalArgumentException("cause");
        logger.asLogger().error("Module {} failed at {}", "A", "ENABLE", cause);
        assertSame(cause, logger.failure());

        logger.forgetFailure();
        logger.asLogger().error("failed", cause);
        assertSame(cause, logger.failure());
    }
}
