package com.thewinterframework.service.processor;

import static javax.lang.model.util.ElementFilter.methodsIn;

import com.google.auto.service.AutoService;
import com.thewinterframework.processor.context.ProcessorContext;
import com.thewinterframework.processor.handler.WinterAnnotationProcessor;
import com.thewinterframework.processor.template.TemplateBuilder;
import com.thewinterframework.service.annotation.expose.Expose;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.NotNull;

@AutoService(WinterAnnotationProcessor.class)
public class ExposeAnnotationProcessor implements WinterAnnotationProcessor {

    public static final @NotNull Pattern ELEMENT_PATTERN = Pattern.compile("(?:<el>)([\\s\\S]*?)(?:<\\/el>)");
    private boolean generated;

    @Override
    public @NotNull Set<Class<? extends Annotation>> getSupportedAnnotations() {
        return Set.of(Expose.class);
    }

    @Override
    public void onRoundStart(final @NotNull ProcessorContext ctx) {
        if (generated || ctx.getRoundEnv().processingOver()) {
            return;
        }

        final var pkg = ctx.getPluginPackageString();
        final var pluginName = ctx.getPluginClass().getSimpleName().toString();
        final var apiElement = ctx.getEnv().getElementUtils().getTypeElement(pkg + "." + pluginName + "API");
        if (apiElement == null) {
            return;
        }

        final var methods = exposedMethods(apiElement, ctx);
        if (methods.isEmpty()) {
            return;
        }

        ctx.wireModule(pkg + ".ExposeAPIModule");
        generateFile(ctx, "generated/ExposeImplementationTemplate.java", "Default", methods);

        TemplateBuilder.fromResource("generated/ExposeModuleTemplate.java")
                .placeholder("PACKAGE", pkg)
                .placeholder("PLUGIN", pluginName)
                .write(ctx, pkg + ".ExposeAPIModule");
        generated = true;
    }

    private @NotNull List<ExposedMethod> exposedMethods(
            final @NotNull TypeElement apiElement, final @NotNull ProcessorContext ctx) {
        return methodsIn(apiElement.getEnclosedElements()).stream()
                .map(method -> exposedMethod(method, ctx))
                .sorted(Comparator.comparing(ExposedMethod::name))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private @NotNull ExposedMethod exposedMethod(
            final @NotNull ExecutableElement method, final @NotNull ProcessorContext ctx) {
        final var returnElement = ctx.getEnv().getTypeUtils().asElement(method.getReturnType());
        if (!(returnElement instanceof TypeElement typeElement)) {
            throw new IllegalArgumentException(
                    "Exposed API method %s must return a declared type".formatted(method.getSimpleName()));
        }

        return new ExposedMethod(method.getSimpleName().toString(), typeElement);
    }

    @Override
    public void handle(
            final @NotNull TypeElement annotation,
            final @NotNull Set<? extends Element> elements,
            final @NotNull ProcessorContext ctx) {}

    @SuppressWarnings("DuplicatedCode")
    public static void generateFile(
            final @NotNull ProcessorContext ctx,
            final @NotNull String templatePath,
            final @NotNull String prefix,
            final @NotNull Iterable<ExposedMethod> methods) {
        final var pkg = ctx.getPluginPackageString();
        final var pluginName = ctx.getPluginClass().getSimpleName().toString();
        TemplateBuilder.fromResource(templatePath)
                .placeholder("PACKAGE", pkg)
                .placeholder("PLUGIN", pluginName)
                .custom(content -> {
                    final var matcher = ELEMENT_PATTERN.matcher(content);
                    final var result = new StringBuilder();
                    int lastEnd = 0;

                    while (matcher.find()) {
                        result.append(content, lastEnd, matcher.start());
                        final var block = matcher.group(1);
                        final var builder = new StringBuilder();

                        for (final var method : methods) {
                            builder.append(block.replace(
                                                    "<TYPE>",
                                                    method.returnType().getQualifiedName())
                                            .replace("<METHOD_NAME>", method.name()))
                                    .append(System.lineSeparator());
                        }
                        result.append(builder);
                        lastEnd = matcher.end();
                    }
                    result.append(content.substring(lastEnd));
                    return result.toString();
                })
                .write(ctx, pkg + "." + prefix + pluginName + "API");
    }

    public record ExposedMethod(
            @NotNull String name, @NotNull TypeElement returnType) {}
}
