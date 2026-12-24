package com.thewinterframework.service.meta.lifecycle;

import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;
import org.jetbrains.annotations.NotNull;

/** Represents a lifecycle method that is reflected. */
public record ReflectLifeCycleMethod(
        @NotNull Class<?> service,
        @NotNull AnnotatedMethodHandle<?> method,
        Class<?> @NotNull [] before,
        Class<?> @NotNull [] after)
        implements LifeCycleMethod {}
