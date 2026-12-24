package com.thewinterframework.expression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.thewinterframework.utils.TimeUnit;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JexlExpressionResolverTest {

    private final @NotNull JexlExpressionResolver resolver = new JexlExpressionResolver();

    @Test
    void readsNestedConfigurationValues() {
        resolver.addContext("config", new Settings(true, Duration.ofMinutes(2), List.of("a", "b")));

        assertEquals(true, resolver.resolve("config.enabled() && config.names().size() == 2", Boolean.class));
        assertEquals(120L, resolver.resolve("config.cooldown().toSeconds()", Long.class));
    }

    @Test
    void returnsNullOrExplainsWhichExpressionIsMissing() {
        resolver.addContext("config", new HashMap<>());

        resolver.addContext("yaml", new PathLookup());

        assertNull(resolver.resolve("config.missing", Boolean.class));
        assertNull(resolver.resolve("yaml.missing", Boolean.class));
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve("config.missing.limit", Long.class));
        assertNull(resolver.resolve("config.missing?.limit", Long.class));
        final var failure = assertThrows(
                IllegalArgumentException.class, () -> resolver.resolveRequired("config.missing", Long.class));
        assertTrue(failure.getMessage().contains("config.missing"));
    }

    @Test
    void convertsAnyNumberThroughTheNumberConverters() {
        resolver.addContext("price", new BigDecimal("12"));

        assertEquals((short) 5, resolver.resolve("5", Short.class));
        assertEquals(12L, resolver.resolve("price", Long.class));
        assertEquals(5L, resolver.resolve("5", Long.class));
    }

    @Test
    void resolvesTimeUnitsFromNamesAndConfiguredText() {
        resolver.addContext("config", Map.of("unit", "minutes"));

        assertEquals(TimeUnit.SECONDS, resolver.resolve("SECONDS", TimeUnit.class));
        assertEquals(TimeUnit.MINUTES, resolver.resolve("config.unit", TimeUnit.class));
    }

    @Test
    void suppliedContextsFollowReloads() {
        final var current = new AtomicReference<>(new Settings(false, Duration.ZERO, List.of()));
        resolver.addContextSupplier("config", current::get);
        assertEquals(false, resolver.resolve("config.enabled()", Boolean.class));

        current.set(new Settings(true, Duration.ZERO, List.of()));
        assertEquals(true, resolver.resolve("config.enabled()", Boolean.class));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "''.getClass().forName('java.lang.Runtime')",
                "''.class.forName('java.lang.Runtime')",
                "config.getClass().getClassLoader()",
                "new('java.io.File', 'x')",
                "config = 5",
                "SECONDS = 5",
                "unknown.value",
                "config.enabeld()",
                "config.enabeld"
            })
    void rejectsExpressionsThatDoMoreThanReadContexts(final @NotNull String expression) {
        resolver.addContext("config", new Settings(true, Duration.ZERO, List.of()));

        final var failure =
                assertThrows(IllegalArgumentException.class, () -> resolver.resolve(expression, Object.class));
        assertTrue(failure.getMessage().contains(expression));
    }

    /** Same shape as the YAML wrapper of the paper module. */
    public record PathLookup() {
        public @Nullable Object get(final @NotNull String path) {
            return null;
        }
    }

    public record Settings(
            boolean enabled,
            @NotNull Duration cooldown,
            @NotNull List<String> names) {}
}
