package com.thewinterframework.plugin.lifecycle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.thewinterframework.plugin.WinterPlugin;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class PluginLifecycleTest {

    @Test
    void runsInPriorityOrderAndReportsFailure() {
        final var events = new ArrayList<String>();
        final var plugin = (WinterPlugin) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {WinterPlugin.class}, (proxy, method, arguments) -> null);
        final var early = new RecordingInterceptor(0, "early", events);
        final var late = new RecordingInterceptor(10, "late", events);
        final var lifecycle = new PluginLifecycle(plugin, List.of(late, early));

        assertThrows(
                IllegalStateException.class,
                () -> lifecycle.run(PluginPhase.LOAD, () -> {
                    events.add("action");
                    throw new IllegalStateException("failed");
                }));
        assertEquals(List.of("early-before", "late-before", "action", "early-failure", "late-failure"), events);

        events.clear();
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> lifecycle.run(PluginPhase.ENABLE, () -> events.add("action")));
        assertEquals(List.of("early-before", "late-before", "action", "late-after", "early-after"), events);
    }

    private record RecordingInterceptor(
            int order, @NotNull String name, @NotNull List<String> events) implements PluginLifecycleInterceptor {

        @Override
        public void before(final @NotNull PluginPhase phase, final @NotNull WinterPlugin plugin) {
            events.add(name + "-before");
        }

        @Override
        public void after(final @NotNull PluginPhase phase, final @NotNull WinterPlugin plugin) {
            events.add(name + "-after");
        }

        @Override
        public void onFailure(
                final @NotNull PluginPhase phase,
                final @NotNull WinterPlugin plugin,
                final @NotNull Throwable failure) {
            events.add(name + "-failure");
        }
    }
}
