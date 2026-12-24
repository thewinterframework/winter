package com.thewinterframework.service.meta.lifecycle;

import org.jetbrains.annotations.NotNull;

/** Represents a lifecycle method that is a runnable. */
public record RunnableLifeCycleMethod(
        @NotNull Class<?> service, @NotNull Runnable method, Class<?> @NotNull [] before, Class<?> @NotNull [] after)
        implements LifeCycleMethod {}
