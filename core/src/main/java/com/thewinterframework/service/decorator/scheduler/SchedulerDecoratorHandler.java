package com.thewinterframework.service.decorator.scheduler;

import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.component.decorator.ComponentDecoratorHandler;
import com.thewinterframework.service.meta.scheduler.SchedulerMethod;
import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;

import org.jetbrains.annotations.NotNull;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public abstract class SchedulerDecoratorHandler<A extends Annotation> implements ComponentDecoratorHandler<A> {

  private final List<SchedulerMethod> registeredMethods = new ArrayList<>();
  private Set<Class<?>> enabledTypes = Set.of();

  @Override
  public void onDiscover(final Class<?> service, final AnnotatedMethodHandle<A> method) {
    final var annotation = method.annotation();
    registeredMethods.add(map(service, annotation, method));
  }

  protected abstract SchedulerMethod map(Class<?> service, A annotation, AnnotatedMethodHandle<A> method);

  @Override
  public final void onComponentsEnabled(final @NotNull List<@NotNull ComponentDescriptor> enabled) {
    enabledTypes = enabled.stream().map(ComponentDescriptor::type).collect(Collectors.toUnmodifiableSet());
  }

  @Override
  public void onPluginEnable(final WinterPlugin plugin) {
    for (final var method : registeredMethods) {
      if (enabledTypes.contains(method.service())) {
        method.schedule(plugin);
      }
    }
  }
}
