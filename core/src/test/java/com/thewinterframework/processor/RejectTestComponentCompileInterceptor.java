package com.thewinterframework.processor;

import com.thewinterframework.component.admission.ComponentDecision;
import com.thewinterframework.processor.component.ComponentCompileInterceptor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.NotNull;

/** Test-only processor extension. */
public final class RejectTestComponentCompileInterceptor implements ComponentCompileInterceptor {

    @Override
    public @NotNull ComponentDecision decide(
            final @NotNull ProcessingEnvironment environment, final @NotNull TypeElement component) {
        return component.getSimpleName().contentEquals("DiscardedComponent")
                ? ComponentDecision.DISCARD
                : ComponentDecision.CONTINUE;
    }
}
