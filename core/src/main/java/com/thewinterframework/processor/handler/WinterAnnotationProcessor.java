package com.thewinterframework.processor.handler;

import com.thewinterframework.processor.context.ProcessorContext;
import com.thewinterframework.processor.extension.WinterProcessorExtension;
import java.lang.annotation.Annotation;
import java.util.Set;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.NotNull;

@Deprecated(forRemoval = false)
public interface WinterAnnotationProcessor extends WinterProcessorExtension {

    @NotNull
    Set<Class<? extends Annotation>> getSupportedAnnotations();

    @Override
    default @NotNull Set<String> supportedAnnotationNames() {
        return getSupportedAnnotations().stream()
                .map(Class::getCanonicalName)
                .collect(java.util.stream.Collectors.toSet());
    }

    default void onInit(final @NotNull ProcessingEnvironment env) {}

    @Override
    default void initialize(final @NotNull ProcessingEnvironment environment) {
        onInit(environment);
    }

    default void onRoundStart(final @NotNull ProcessorContext ctx) {}

    @Override
    default void onRoundStarted(final @NotNull ProcessorContext context) {
        onRoundStart(context);
    }

    void handle(
            final @NotNull TypeElement annotation,
            final @NotNull Set<? extends Element> elements,
            final @NotNull ProcessorContext ctx);

    @Override
    default void process(
            final @NotNull TypeElement annotation,
            final @NotNull Set<? extends Element> elements,
            final @NotNull ProcessorContext context) {
        handle(annotation, elements, context);
    }

    default void onRoundEnd(final @NotNull ProcessorContext ctx) {}

    @Override
    default void onRoundFinished(final @NotNull ProcessorContext context) {
        onRoundEnd(context);
    }

    default void onProcessingComplete(final @NotNull ProcessorContext ctx) {}

    @Override
    default void onProcessingFinished(final @NotNull ProcessorContext context) {
        onProcessingComplete(context);
    }
}
