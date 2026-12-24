package com.thewinterframework.processor.extension;

import com.thewinterframework.processor.context.ProcessorContext;
import java.util.Set;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.NotNull;

/**
 * Service-provider interface for addon annotation processors.
 *
 * <p>Register implementations through {@link java.util.ServiceLoader}. Annotation names are strings so an addon can
 * remain optional without forcing its annotation types into Winter's processor class loader.
 */
public interface WinterProcessorExtension {

    @NotNull
    Set<String> supportedAnnotationNames();

    default int order() {
        return 0;
    }

    default void initialize(final @NotNull ProcessingEnvironment environment) {}

    default void onRoundStarted(final @NotNull ProcessorContext context) {}

    void process(
            @NotNull TypeElement annotation,
            @NotNull Set<? extends Element> elements,
            @NotNull ProcessorContext context);

    default void onRoundFinished(final @NotNull ProcessorContext context) {}

    default void onProcessingFinished(final @NotNull ProcessorContext context) {}
}
