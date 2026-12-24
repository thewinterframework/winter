package com.thewinterframework.expression;

import com.thewinterframework.component.ComponentUtils;
import com.thewinterframework.expression.converter.Converter;
import com.thewinterframework.expression.converter.ConverterRegistry;
import com.thewinterframework.utils.TimeUnit;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.apache.commons.jexl3.JexlBuilder;
import org.apache.commons.jexl3.JexlContext;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlException;
import org.apache.commons.jexl3.JexlFeatures;
import org.apache.commons.jexl3.MapContext;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Resolves expressions with JEXL. Expressions only read values: assignments, loops, lambdas and object creation are
 * rejected, and JDK types are limited by {@link ExpressionPermissions}.
 *
 * <p>A misspelled property or method fails. A missing map or YAML key is null; use the {@code ?.} operator to read
 * through it.
 */
public class JexlExpressionResolver implements ExpressionResolver {

    private static final int EXPRESSION_CACHE_SIZE = 512;

    private final @NotNull JexlEngine jexl = new JexlBuilder()
            .cache(EXPRESSION_CACHE_SIZE)
            .strict(true)
            .silent(false)
            .safe(false)
            .features(new JexlFeatures()
                    .sideEffect(false)
                    .sideEffectGlobal(false)
                    .newInstance(false)
                    .loops(false)
                    .lambda(false)
                    .annotation(false)
                    .pragma(false))
            .permissions(new ExpressionPermissions())
            .create();

    private final @NotNull JexlContext context = new LiveContext();
    private final @NotNull ConverterRegistry converters = new ConverterRegistry();

    public JexlExpressionResolver() {
        addConverter(String.class, TimeUnit.class, name -> TimeUnit.valueOf(name.toUpperCase(Locale.ROOT)));
        addConverter(Number.class, Long.class, Number::longValue);
        addConverter(Number.class, Integer.class, Number::intValue);
        addConverter(Number.class, Double.class, Number::doubleValue);
        addConverter(Number.class, Float.class, Number::floatValue);
        addConverter(Number.class, Short.class, Number::shortValue);
        addConverter(Number.class, Byte.class, Number::byteValue);
        addConverter(String.class, Boolean.class, Boolean::parseBoolean);
        addConverter(String.class, Component.class, ComponentUtils::miniMessage);

        for (final var value : TimeUnit.values()) {
            addContext(value.name(), value);
            addContext(value.name().toLowerCase(Locale.ROOT), value);
        }
    }

    @Override
    public <T> @Nullable T resolve(final @NotNull String expression, final @NotNull Class<T> expectedReturnType) {
        try {
            final var result = jexl.createExpression(expression).evaluate(context);
            return converters.convert(result, expectedReturnType);
        } catch (final JexlException | IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Cannot resolve expression '" + expression + "' as " + expectedReturnType.getSimpleName() + ": "
                            + exception.getMessage(),
                    exception);
        }
    }

    @Override
    public void addContext(final @NotNull String key, final @NotNull Object value) {
        context.set(key, Objects.requireNonNull(value, "value"));
    }

    @Override
    public void addContextSupplier(final @NotNull String key, final @NotNull Supplier<?> supplier) {
        context.set(key, new LiveValue(Objects.requireNonNull(supplier, "supplier")));
    }

    @Override
    public <S, T> void addConverter(
            final @NotNull Class<S> source, final @NotNull Class<T> target, final @NotNull Converter<S, T> converter) {
        converters.register(source, target, converter);
    }

    private record LiveValue(@NotNull Supplier<?> supplier) {}

    /** Components add contexts from worker threads, so the map must be concurrent. */
    private static final class LiveContext extends MapContext {

        private LiveContext() {
            super(new ConcurrentHashMap<>());
        }

        @Override
        public @Nullable Object get(final @NotNull String name) {
            final var value = super.get(name);
            return value instanceof final LiveValue live ? live.supplier().get() : value;
        }
    }
}
