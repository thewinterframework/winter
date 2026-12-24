package com.thewinterframework.utils;

import org.jetbrains.annotations.NotNull;

/**
 * Represents a tuple of two values.
 *
 * @param <F> The type of the first value.
 * @param <S> The type of the second value.
 */
public record Tuple<F, S>(@NotNull F first, @NotNull S second) {
    public static <F, S> @NotNull Tuple<F, S> of(final @NotNull F first, final @NotNull S second) {
        return new Tuple<>(first, second);
    }
}
