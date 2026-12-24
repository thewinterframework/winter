package com.thewinterframework.component;

import com.google.inject.Binder;
import com.thewinterframework.component.admission.ComponentDecision;
import com.thewinterframework.component.admission.SkippedComponent;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.decorator.ComponentDecorator;
import com.thewinterframework.component.decorator.ComponentDecoratorHandler;
import com.thewinterframework.component.interceptor.ComponentInterceptor;
import com.thewinterframework.component.lifecycle.ComponentPhase;
import com.thewinterframework.component.meta.ComponentDependencies;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterDiagnostics;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.service.decorator.lifecycle.OnReloadDecoratorHandler;
import com.thewinterframework.utils.reflect.Reflections;
import java.lang.annotation.Annotation;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

/** Registry for unified components and their decorators. */
public class ComponentManager {

    private final @NotNull Map<Class<? extends ComponentDecoratorHandler<?>>, ComponentDecoratorHandler<?>> decorators =
            new LinkedHashMap<>();
    private final @NotNull Map<Class<?>, ComponentDescriptor> components = new LinkedHashMap<>();

    private final @NotNull List<SkippedComponent> skipped = new CopyOnWriteArrayList<>();

    public ComponentManager() {
        // Always present: ReloadServiceManager accepts callbacks even when no component declares @OnReload.
        decorators.put(OnReloadDecoratorHandler.class, new OnReloadDecoratorHandler());
    }

    /**
     * Runs admission policies and registers the component only when every policy accepts it. Admission happens before
     * decorator discovery and dependency-injection configuration.
     *
     * @param context the candidate component context
     * @param interceptors interceptors that apply to the candidate
     * @return {@code true} when the component was registered
     * @throws Exception when an admission policy fails
     */
    public boolean registerComponent(
            final @NotNull ComponentContext context,
            final @NotNull Collection<? extends ComponentInterceptor> interceptors)
            throws Exception {
        return registerComponent(context, interceptors, ComponentPhase.LOAD);
    }

    public boolean registerComponent(
            final @NotNull ComponentContext context,
            final @NotNull Collection<? extends ComponentInterceptor> interceptors,
            final ComponentPhase @NotNull ... phases)
            throws Exception {
        for (final var phase : phases) {
            if (!admitInterceptors(context, interceptors, phase)) {
                return false;
            }
        }
        final var candidates = decoratorCandidates(context.componentType());
        for (final var phase : phases) {
            if (!admitDecorators(context, candidates.values(), phase)) {
                return false;
            }
        }
        decorators.putAll(candidates);
        discoverDecorators(context.descriptor());
        return true;
    }

    public boolean admits(
            final @NotNull ComponentContext context,
            final @NotNull Collection<? extends ComponentInterceptor> interceptors,
            final @NotNull ComponentPhase phase)
            throws Exception {
        if (!admitInterceptors(context, interceptors, phase)) {
            return false;
        }
        return admitDecorators(
                context, decoratorCandidates(context.componentType()).values(), phase);
    }

    private boolean admitInterceptors(
            final @NotNull ComponentContext context,
            final @NotNull Collection<? extends ComponentInterceptor> interceptors,
            final @NotNull ComponentPhase phase)
            throws Exception {
        final var orderedInterceptors = interceptors.stream()
                .sorted(Comparator.comparingInt(ComponentInterceptor::order)
                        .thenComparing(interceptor -> interceptor.getClass().getName()))
                .toList();
        for (final var interceptor : orderedInterceptors) {
            if (interceptor.decide(phase, context) == ComponentDecision.DISCARD) {
                skipDiscarded(context, phase, interceptor);
                return false;
            }
        }

        return true;
    }

    private boolean admitDecorators(
            final @NotNull ComponentContext context,
            final @NotNull Collection<? extends ComponentDecoratorHandler<?>> candidates,
            final @NotNull ComponentPhase phase)
            throws Exception {
        final var orderedDecorators = candidates.stream()
                .sorted(Comparator.comparing(handler -> handler.getClass().getName()))
                .toList();
        for (final var decorator : orderedDecorators) {
            if (decorator.decide(phase, context) == ComponentDecision.DISCARD) {
                skipDiscarded(context, phase, decorator);
                return false;
            }
        }

        return true;
    }

    private void skipDiscarded(
            final @NotNull ComponentContext context,
            final @NotNull ComponentPhase phase,
            final @NotNull Object policy) {
        skip(
                context.plugin(),
                new SkippedComponent(
                        context.componentType().getName(),
                        phase,
                        "discarded by " + policy.getClass().getName()));
    }

    void skip(final @NotNull WinterPlugin plugin, final @NotNull SkippedComponent component) {
        skipped.add(component);
        WinterDiagnostics.log(plugin, "Skipped {} at {}: {}", component.type(), component.phase(), component.reason());
    }

    /**
     * Returns the components that do not run, in the order in which they were skipped. Components that a
     * {@code ComponentCompileInterceptor} discarded are not in the plugin, so they are not listed.
     *
     * @return the skipped components
     */
    @Unmodifiable
    public @NotNull List<@NotNull SkippedComponent> skipped() {
        return List.copyOf(skipped);
    }

    public void injectDecorators(final @NotNull WinterPlugin plugin) {
        decorators.values().forEach(plugin.getInjector()::injectMembers);
    }

    @SuppressWarnings("unchecked")
    private void discoverDecorators(final @NotNull ComponentDescriptor component) throws ReflectiveOperationException {
        final var componentType = component.type();
        for (final var decoratorAnnotation :
                Reflections.findClassAnnotations(componentType, ComponentDecorator.class)) {
            final var decorator = decoratorAnnotation.annotationType().getAnnotation(ComponentDecorator.class);
            final var handler = (ComponentDecoratorHandler<Annotation>)
                    decorators.computeIfAbsent(decorator.value(), this::createInstance);
            handler.onDiscoverOnType(componentType, decoratorAnnotation);
        }

        for (final var decoratedMethod : Reflections.findMethodsWith(componentType, ComponentDecorator.class)) {
            final var decoratorAnnotation = decoratedMethod.annotation();
            final var handler = (ComponentDecoratorHandler<Annotation>)
                    decorators.computeIfAbsent(decoratorAnnotation.value(), this::createInstance);
            handler.onDiscover(componentType, decoratedMethod.annotatedWith(handler.getAnnotationType()));
        }

        components.put(componentType, component);
    }

    private @NotNull Map<Class<? extends ComponentDecoratorHandler<?>>, ComponentDecoratorHandler<?>>
            decoratorCandidates(final @NotNull Class<?> componentType) throws ReflectiveOperationException {
        final Map<Class<? extends ComponentDecoratorHandler<?>>, ComponentDecoratorHandler<?>> candidates =
                new LinkedHashMap<>();
        for (final var decoratorAnnotation :
                Reflections.findClassAnnotations(componentType, ComponentDecorator.class)) {
            addCandidate(
                    candidates,
                    decoratorAnnotation
                            .annotationType()
                            .getAnnotation(ComponentDecorator.class)
                            .value());
        }
        for (final var decoratedMethod : Reflections.findMethodsWith(componentType, ComponentDecorator.class)) {
            addCandidate(candidates, decoratedMethod.annotation().value());
        }
        return candidates;
    }

    private void addCandidate(
            final @NotNull Map<Class<? extends ComponentDecoratorHandler<?>>, ComponentDecoratorHandler<?>> candidates,
            final @NotNull Class<? extends ComponentDecoratorHandler<?>> handlerType) {
        candidates.computeIfAbsent(handlerType, type -> {
            final var existing = decorators.get(type);
            return existing == null ? createInstance(type) : existing;
        });
    }

    public void loadDecorators(final @NotNull WinterPlugin plugin) {
        decorators.values().forEach(handler -> handler.onPluginLoad(plugin));
    }

    public void configureDecorators(final @NotNull Binder binder) {
        decorators.values().forEach(handler -> handler.onConfigure(binder));
    }

    public void enableDecorators(
            final @NotNull WinterPlugin plugin,
            final @NotNull List<@NotNull ComponentDescriptor> enabled,
            final @NotNull ComponentDependencies dependencies) {
        decorators.values().forEach(handler -> handler.onComponentsEnabled(enabled, dependencies));
        decorators.values().forEach(handler -> handler.onPluginEnable(plugin));
    }

    public void disableDecorators(final @NotNull WinterPlugin plugin) {
        RuntimeException failure = null;
        for (final var handler : decorators.values()) {
            try {
                handler.onPluginDisable(plugin);
            } catch (final RuntimeException exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    @Nullable
    public <T extends ComponentDecoratorHandler<?>> T getDecorator(final @NotNull Class<T> handlerType) {
        final var handler = decorators.get(handlerType);
        return handler == null ? null : handlerType.cast(handler);
    }

    public @NotNull Set<ComponentDescriptor> components() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(components.values()));
    }

    private <T> @NotNull T createInstance(final @NotNull Class<T> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (final ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot create component extension " + type.getName(), exception);
        }
    }
}
