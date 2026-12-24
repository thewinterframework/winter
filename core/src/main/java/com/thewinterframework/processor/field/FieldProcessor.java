package com.thewinterframework.processor.field;

import com.thewinterframework.processor.context.ProcessorContext;
import com.thewinterframework.processor.handler.WinterAnnotationProcessor;
import java.util.Set;
import java.util.stream.Collectors;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import org.jetbrains.annotations.NotNull;

public abstract class FieldProcessor implements WinterAnnotationProcessor {
    @Override
    public void handle(
            final @NotNull TypeElement annotation,
            final @NotNull Set<? extends Element> elements,
            final @NotNull ProcessorContext ctx) {
        final var fields = elements.stream()
                .filter(e -> e.getKind() == ElementKind.FIELD)
                .map(e -> (VariableElement) e)
                .collect(Collectors.toSet());

        if (!fields.isEmpty()) {
            processFields(annotation, fields, ctx);
        }
    }

    protected abstract void processFields(
            @NotNull TypeElement annotation, @NotNull Set<VariableElement> fields, @NotNull ProcessorContext ctx);
}
