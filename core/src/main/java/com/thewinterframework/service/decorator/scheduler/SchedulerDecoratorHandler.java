package com.thewinterframework.service.decorator.scheduler;

import com.thewinterframework.component.decorator.ComponentDecoratorHandler;
import com.thewinterframework.component.meta.ComponentDependencies;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.service.meta.scheduler.SchedulerMethod;
import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

public abstract class SchedulerDecoratorHandler<A extends Annotation> implements ComponentDecoratorHandler<A> {

    private final @NotNull List<SchedulerMethod> registeredMethods = new ArrayList<>();
    private @NotNull Set<Class<?>> enabledTypes = Set.of();

    @Override
    public void onDiscover(final @NotNull Class<?> service, final @NotNull AnnotatedMethodHandle<A> method) {
        final var annotation = method.annotation();
        registeredMethods.add(map(service, annotation, method));
    }

    protected abstract @NotNull SchedulerMethod map(
            @NotNull Class<?> service, @NotNull A annotation, @NotNull AnnotatedMethodHandle<A> method);

    @Override
    public final void onComponentsEnabled(
            final @NotNull List<@NotNull ComponentDescriptor> enabled,
            final @NotNull ComponentDependencies dependencies) {
        enabledTypes = enabled.stream().map(ComponentDescriptor::type).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void onPluginEnable(final @NotNull WinterPlugin plugin) {
        for (final var method : registeredMethods) {
            if (enabledTypes.contains(method.service())) {
                method.schedule(plugin);
            }
        }
    }
}
