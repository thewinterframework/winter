package com.thewinterframework.service.meta.scheduler;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.utils.TimeUnit;
import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;
import org.jetbrains.annotations.NotNull;

/**
 * Represents a repeating task method
 *
 * @param service The service class
 * @param method The method to execute
 * @param delay The delay before the task starts
 * @param every The delay between each execution
 * @param unit The time unit of the delay
 * @param async Whether the task should be executed
 */
public record RepeatingTaskMethod(
        @NotNull Class<?> service,
        @NotNull AnnotatedMethodHandle<?> method,
        @NotNull String delay,
        @NotNull String every,
        @NotNull String unit,
        @NotNull String async)
        implements SchedulerMethod {
    @Override
    public int schedule(final @NotNull WinterPlugin plugin) {
        final var scheduler = plugin.getScheduler();
        final var expressionResolver = plugin.getExpressionResolver();

        final long delayParsed = expressionResolver.resolveRequired(delay, Long.class);
        final long everyParsed = expressionResolver.resolveRequired(every, Long.class);
        final var unitParsed = expressionResolver.resolveRequired(unit, TimeUnit.class);
        final var asyncParsed = expressionResolver.resolveRequired(async, Boolean.class);

        if (asyncParsed) {
            return scheduler.runAtFixedRateAsync(
                    () -> {
                        try {
                            method.invoke(service, plugin.getInjector());
                        } catch (final Throwable e) {
                            plugin.getSLF4JLogger().error("Error while executing repeating task", e);
                        }
                    },
                    delayParsed,
                    everyParsed,
                    unitParsed);
        }

        return scheduler.runAtFixedRateSync(
                () -> {
                    try {
                        method.invoke(service, plugin.getInjector());
                    } catch (final Throwable e) {
                        plugin.getSLF4JLogger().error("Error while executing repeating task", e);
                    }
                },
                delayParsed,
                everyParsed,
                unitParsed);
    }
}
