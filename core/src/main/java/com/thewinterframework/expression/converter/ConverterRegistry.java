package com.thewinterframework.expression.converter;

import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Converts expression results, falling back to converters registered for a supertype of the result. */
public class ConverterRegistry {
    private final @NotNull Map<ConverterKey<?, ?>, Converter<?, ?>> converters = new ConcurrentHashMap<>();

    public <S, T> void register(
            final @NotNull Class<S> source, final @NotNull Class<T> target, final @NotNull Converter<S, T> converter) {
        converters.put(new ConverterKey<>(source, target), converter);
    }

    /**
     * Converts a value. The converter of the closest superclass wins over those of interfaces.
     *
     * @param source the value to convert
     * @param target the type to convert to
     * @return the converted value, or null if the source is null
     * @throws IllegalArgumentException if no converter accepts the value
     */
    @SuppressWarnings("unchecked")
    public <S, T> @Nullable T convert(final @Nullable S source, final @NotNull Class<T> target) {
        if (source == null) {
            return null;
        }
        if (target.isInstance(source)) {
            return (T) source;
        }

        final var converter = (Converter<S, T>) findConverter(source.getClass(), target);
        if (converter == null) {
            throw new IllegalArgumentException(
                    "No converter found for " + source.getClass().getName() + " to " + target.getName());
        }
        return converter.convert(source);
    }

    private @Nullable Converter<?, ?> findConverter(final @NotNull Class<?> source, final @NotNull Class<?> target) {
        for (Class<?> type = source; type != null; type = type.getSuperclass()) {
            final var converter = converters.get(new ConverterKey<>(type, target));
            if (converter != null) {
                return converter;
            }
        }
        return converters.entrySet().stream()
                .filter(entry -> entry.getKey().target().equals(target))
                .filter(entry -> entry.getKey().source().isInterface()
                        && entry.getKey().source().isAssignableFrom(source))
                .min(Comparator.comparing(entry -> entry.getKey().source().getName()))
                .<Converter<?, ?>>map(Map.Entry::getValue)
                .orElse(null);
    }

    private record ConverterKey<S, T>(
            @NotNull Class<S> source, @NotNull Class<T> target) {}
}
