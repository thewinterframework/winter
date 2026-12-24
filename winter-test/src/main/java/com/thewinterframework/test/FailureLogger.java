package com.thewinterframework.test;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.helpers.MessageFormatter;

/** Remembers the first error that Winter logs, so that a failed test shows it instead of only the log. */
final class FailureLogger {
    private final @NotNull AtomicReference<@Nullable Throwable> failure = new AtomicReference<>();
    private final @NotNull Logger logger;

    FailureLogger(final @NotNull Class<?> bootClass) {
        final var target = LoggerFactory.getLogger(bootClass);
        this.logger = (Logger) Proxy.newProxyInstance(
                Logger.class.getClassLoader(), new Class<?>[] {Logger.class}, (proxy, method, arguments) -> {
                    if (method.getName().equals("error")) {
                        remember(arguments);
                    }
                    return method.invoke(target, arguments);
                });
    }

    private void remember(final @Nullable Object @NotNull [] arguments) {
        // The overloads are error(message, throwable), error(format, value, value) and error(format, values...).
        final var values = arguments.length == 2 && arguments[1] instanceof final Object[] array
                ? array
                : Arrays.copyOfRange(arguments, 1, arguments.length);
        final var logged = MessageFormatter.arrayFormat(String.valueOf(arguments[0]), values);
        final var cause = logged.getThrowable();
        failure.compareAndSet(null, cause == null ? new IllegalStateException(logged.getMessage()) : cause);
    }

    @NotNull
    Logger asLogger() {
        return logger;
    }

    @Nullable
    Throwable failure() {
        return failure.get();
    }

    void forgetFailure() {
        failure.set(null);
    }
}
