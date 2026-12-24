package com.thewinterframework.component.interceptor;

import com.thewinterframework.component.admission.ComponentDecision;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.lifecycle.ComponentPhase;
import org.jetbrains.annotations.NotNull;

/** Intercepts a component lifecycle without coupling the component to its infrastructure. */
public interface ComponentInterceptor {

    /**
     * Evaluates the component before decorator discovery and dependency-injection binding.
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

    default int order() {
        return 0;
    }

    default void before(final @NotNull ComponentPhase phase, final @NotNull ComponentContext context)
            throws Exception {}

    default void after(final @NotNull ComponentPhase phase, final @NotNull ComponentContext context) throws Exception {}

    default void onFailure(
            final @NotNull ComponentPhase phase,
            final @NotNull ComponentContext context,
            final @NotNull Throwable failure) {}
}
