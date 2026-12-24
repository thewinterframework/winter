package com.thewinterframework.utils.reflect;

import com.thewinterframework.processor.config.WinterProperties;
import java.util.Locale;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.Name;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import org.jetbrains.annotations.NotNull;

public final class ProcessorUtils {
    private ProcessorUtils() {}

    public enum ProjectType {
        API,
        IMPL
    }

    public static @NotNull ProjectType getProjectType(final @NotNull ProcessingEnvironment env) {
        final var typeRaw = WinterProperties.load(env).get("winter.project.type", "plugin.type", "IMPL");
        return ProjectType.valueOf(typeRaw.toUpperCase(Locale.ROOT));
    }

    public static boolean isChild(final @NotNull TypeMirror child, final @NotNull String rootQualifiedName) {
        final var childType = (DeclaredType) child;
        final var childElement = (TypeElement) childType.asElement();

        return childElement.getInterfaces().stream()
                .map(interfaces -> (DeclaredType) interfaces)
                .map(DeclaredType::asElement)
                .map(TypeElement.class::cast)
                .map(TypeElement::getQualifiedName)
                .map(Name::toString)
                .anyMatch(name -> name.equals(rootQualifiedName));
    }

    public static boolean isChild(final @NotNull TypeMirror child, final @NotNull TypeMirror root) {
        final var rootType = (DeclaredType) root;
        final var rootElement = (TypeElement) rootType.asElement();
        final var rootQualifiedName = rootElement.getQualifiedName().toString();

        return isChild(child, rootQualifiedName);
    }

    public static @NotNull Element asElement(final @NotNull ProcessingEnvironment env, final @NotNull Class<?> type) {
        return env.getElementUtils().getTypeElement(type.getCanonicalName());
    }
}
