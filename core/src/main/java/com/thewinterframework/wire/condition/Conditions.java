package com.thewinterframework.wire.condition;

import com.google.inject.Injector;
import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.wire.condition.annotation.Requires;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.lang.reflect.AnnotatedElement;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Evaluates the {@link Requires} annotations of components and modules. */
public final class Conditions {
    private Conditions() {}

    /**
     * Evaluates every condition that applies to the stage of the context.
     *
     * @param element the annotated class
     * @param context the plugin, class and stage
     * @param injector creates the conditions; {@code null} at LOAD, where they need a no-argument constructor
     * @return whether all of them match
     * @throws Exception when a condition cannot be created
     */
    public static boolean match(
            final @NotNull AnnotatedElement element,
            final @NotNull ConditionContext context,
            final @Nullable Injector injector)
            throws Exception {
        for (final var annotation : element.getAnnotations()) {
            final var conditional = annotation.annotationType().getAnnotation(Requires.class);
            if (conditional == null) {
                continue;
            }
            final var condition = context.getStage() == Stage.LOAD || injector == null
                    ? conditional.value().getDeclaredConstructor().newInstance()
                    : injector.getInstance(conditional.value());
            if (condition.appliesTo(context.getStage()) && !condition.matches(context, annotation)) {
                return false;
            }
        }
        return true;
    }
}
