package com.thewinterframework.wire.condition;

import com.google.inject.Injector;
import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.wire.condition.annotation.Requires;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.lang.annotation.Annotation;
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
        return firstFailure(element, context, injector) == null;
    }

    /**
     * Finds the first condition that applies to the stage of the context and does not match.
     *
     * @param element the annotated class
     * @param context the plugin, class and stage
     * @param injector creates the conditions; {@code null} at LOAD, where they need a no-argument constructor
     * @return a description of the condition, or {@code null} when all of them match
     * @throws Exception when a condition cannot be created
     */
    public static @Nullable String firstFailure(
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
                return describe(annotation) + " does not match";
            }
        }
        return null;
    }

    private static @NotNull String describe(final @NotNull Annotation annotation) {
        final var text = annotation.toString();
        final var values = text.indexOf('(');
        return "@" + annotation.annotationType().getSimpleName() + (values < 0 ? "" : text.substring(values));
    }

    /**
     * Checks whether a component has a condition that is evaluated at a stage.
     *
     * @param componentClass the annotated class
     * @param stage the stage
     * @return whether at least one condition applies
     */
    public static boolean hasCondition(final @NotNull Class<?> componentClass, final @NotNull Stage stage) {
        for (final var annotation : componentClass.getAnnotations()) {
            final var conditional = annotation.annotationType().getAnnotation(Requires.class);
            if (conditional == null) {
                continue;
            }
            try {
                if (conditional.value().getDeclaredConstructor().newInstance().appliesTo(stage)) {
                    return true;
                }
            } catch (final ReflectiveOperationException exception) {
                throw new IllegalStateException(
                        "Cannot create condition " + conditional.value().getName(), exception);
            }
        }
        return false;
    }
}
