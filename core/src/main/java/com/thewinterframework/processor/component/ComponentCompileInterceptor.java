package com.thewinterframework.processor.component;

import com.thewinterframework.component.admission.ComponentDecision;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.NotNull;

/** Compile-time admission policy discovered through {@link java.util.ServiceLoader}. */
public interface ComponentCompileInterceptor {

    default int order() {
        return 0;
    }

    @NotNull
    ComponentDecision decide(@NotNull ProcessingEnvironment environment, @NotNull TypeElement component);
}
