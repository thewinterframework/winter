package com.thewinterframework.component.decorator;

import com.google.inject.Binder;
import com.thewinterframework.component.admission.ComponentDecision;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.lifecycle.ComponentPhase;
import com.thewinterframework.component.meta.ComponentDependencies;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;
import java.lang.annotation.Annotation;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Handles a reusable type- or method-level component decorator. */
public interface ComponentDecoratorHandler<A extends Annotation> {

    @NotNull
    Class<A> getAnnotationType();

    /**
     * Evaluates a component that declares this decorator before discovery callbacks and binding.
     *
     * @param context the candidate component
     * @return {@link ComponentDecision#DISCARD} to remove the component from the pipeline
     * @throws Exception when the admission policy cannot be evaluated
     */
    default @NotNull ComponentDecision decide(final @NotNull ComponentContext context) throws Exception {
        return ComponentDecision.CONTINUE;
    }

    /** Decides admission at a specific lifecycle boundary. */
    default @NotNull ComponentDecision decide(
            final @NotNull ComponentPhase phase, final @NotNull ComponentContext context) throws Exception {
        return phase == ComponentPhase.LOAD ? decide(context) : ComponentDecision.CONTINUE;
    }

    default void onDiscover(final @NotNull Class<?> component, final @NotNull AnnotatedMethodHandle<A> method) {}

    default void onDiscoverOnType(final @NotNull Class<?> component, final @NotNull A annotation) {}

    default void onConfigure(final @NotNull Binder binder) {}

    default void onPluginLoad(final @NotNull WinterPlugin plugin) {}

    /**
     * Reports which components passed ENABLE admission, in component order, before {@link #onPluginEnable}. Handlers
     * must not run callbacks for any other component.
     *
     * @param enabled the enabled components
     * @param dependencies what each component receives by injection
     */
    default void onComponentsEnabled(
            final @NotNull List<@NotNull ComponentDescriptor> enabled,
            final @NotNull ComponentDependencies dependencies) {}

    default void onPluginEnable(final @NotNull WinterPlugin plugin) {}

    default void onPluginDisable(final @NotNull WinterPlugin plugin) {}
}
