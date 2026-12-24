package com.thewinterframework.expression.converter;

import org.jetbrains.annotations.NotNull;

public interface Converter<S, T> {
    @NotNull
    T convert(@NotNull S source);
}
