package com.thewinterframework.component;

import com.google.inject.Binder;
import com.google.inject.Key;
import com.google.inject.Provider;
import com.google.inject.Scope;
import com.google.inject.Scopes;
import com.thewinterframework.component.admission.SkippedComponent;
import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.component.annotation.SyncLoading;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.handler.ComponentHandler;
import com.thewinterframework.component.interceptor.ComponentInterceptor;
import com.thewinterframework.component.lifecycle.ComponentPhase;
import com.thewinterframework.component.meta.ComponentDependencies;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.component.meta.ComponentOrder;
import com.thewinterframework.plugin.WinterDiagnostics;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.PluginModule;
import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.processor.wire.WiredClasses;
import com.thewinterframework.service.ReloadServiceManager;
import com.thewinterframework.wire.condition.Conditions;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Runtime module for every class declared with the unified {@link Component} model. */
@SyncLoading
public final class ComponentModule implements PluginModule {

    /** Guice creates {@link Scopes#SINGLETON} bindings with the injector, before ENABLE conditions are known. */
    private static final @NotNull Scope LAZY_SINGLETON = new Scope() {
        @Override
        public <T> @NotNull Provider<T> scope(final @NotNull Key<T> key, final @NotNull Provider<T> unscoped) {
            return Scopes.SINGLETON.scope(key, unscoped);
        }

        @Override
        public @NotNull String toString() {
            return "ComponentModule.LAZY_SINGLETON";
        }
    };

    private final @NotNull ComponentManager componentManager = new ComponentManager();
    private final @NotNull Map<Class<? extends ComponentHandler>, ComponentHandler> handlers = new LinkedHashMap<>();
    private final @NotNull Map<Class<? extends ComponentInterceptor>, ComponentInterceptor> interceptors =
            new LinkedHashMap<>();
    private final @NotNull Set<Class<? extends ComponentInterceptor>> globalInterceptors = new HashSet<>();
    private final @NotNull ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private @NotNull List<ComponentDescriptor> components = List.of();
    private @NotNull List<ComponentDescriptor> enabledComponents = List.of();
    private @NotNull ComponentDependencies dependencies = ComponentDependencies.NONE;
    private boolean enabledKnown;

    @Override
    public boolean onLoad(final @NotNull WinterPlugin plugin) throws Exception {
        try {
            return loadComponents(plugin);
        } catch (final Exception | Error failure) {
            executor.close();
            throw failure;
        }
    }

    /** Returns the accepted components, in component order. */
    @NotNull
    List<@NotNull ComponentDescriptor> components() {
        return components;
    }

    /** Returns whether a component is enabled, or {@code null} before ENABLE decides it. */
    @Nullable
    Boolean isEnabled(final @NotNull ComponentDescriptor component) {
        return enabledKnown ? enabledComponents.contains(component) : null;
    }

    private boolean loadComponents(final @NotNull WinterPlugin plugin) throws Exception {
        discoverExtensions(plugin);

        final var discovered = new ArrayList<ComponentDescriptor>();
        final var wire = WiredClasses.open(plugin, Component.class);
        WiredClasses.missingPlugins(wire, plugin)
                .forEach((type, required) -> componentManager.skip(
                        plugin,
                        new SkippedComponent(
                                type, ComponentPhase.LOAD, "@RequiresPlugin(\"" + required + "\") does not match")));
        for (final var componentType : WiredClasses.load(wire, plugin)) {
            final var descriptor = ComponentDescriptor.from(componentType);
            final var context = new ConditionContext(plugin, componentType, Stage.LOAD);
            final var failure = Conditions.firstFailure(componentType, context, null);
            if (failure != null) {
                componentManager.skip(
                        plugin, new SkippedComponent(componentType.getName(), ComponentPhase.LOAD, failure));
                continue;
            }

            registerExplicitInterceptors(descriptor);
            if (!componentManager.registerComponent(
                    new ComponentContext(plugin, descriptor),
                    selectedInterceptors(descriptor),
                    ComponentPhase.LOAD,
                    ComponentPhase.INJECTION)) {
                continue;
            }
            registerExplicitHandlers(descriptor);
            discovered.add(descriptor);
        }

        components = ComponentOrder.resolve(discovered);
        componentManager.loadDecorators(plugin);
        runPhase(plugin, ComponentPhase.LOAD, components);
        WinterDiagnostics.log(plugin, "Loaded {} components", components.size());
        return true;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void configure(final @NotNull Binder binder) {
        binder.bind(ComponentManager.class).toInstance(componentManager);
        binder.bind(ReloadServiceManager.class).in(Scopes.SINGLETON);

        for (final var component : components) {
            final var conditional = Conditions.hasCondition(component.type(), Stage.ENABLE);
            binder.bind((Class) component.type()).in(conditional ? LAZY_SINGLETON : Scopes.SINGLETON);
        }

        componentManager.configureDecorators(binder);
        orderedHandlers().forEach(handler -> handler.configure(binder, supportedComponents(handler)));
    }

    @Override
    public boolean onEnable(final @NotNull WinterPlugin plugin) throws Exception {
        injectExtensions(plugin);
        componentManager.injectDecorators(plugin);
        final var enabled = new ArrayList<ComponentDescriptor>();
        for (final var component : components) {
            final var context = new ConditionContext(plugin, component.type(), Stage.ENABLE);
            final var failure = Conditions.firstFailure(component.type(), context, plugin.getInjector());
            if (failure != null) {
                componentManager.skip(
                        plugin, new SkippedComponent(component.type().getName(), ComponentPhase.ENABLE, failure));
            } else if (componentManager.admits(
                    new ComponentContext(plugin, component), selectedInterceptors(component), ComponentPhase.ENABLE)) {
                enabled.add(component);
            }
        }

        // Resolved from every component: a skipped one may still connect two enabled ones.
        dependencies = ComponentDependencies.resolve(plugin.getInjector(), components);
        enabledComponents = dependencies.order(enabled);
        enabledKnown = true;
        runPhase(plugin, ComponentPhase.INJECTION, enabledComponents);
        runPhase(plugin, ComponentPhase.ENABLE, enabledComponents);
        componentManager.enableDecorators(plugin, enabledComponents, dependencies);
        WinterDiagnostics.log(plugin, "Enabled {} components", enabled.size());
        return true;
    }

    @Override
    public boolean onDisable(final @NotNull WinterPlugin plugin) throws Exception {
        try {
            Exception failure = null;
            try {
                componentManager.disableDecorators(plugin);
            } catch (final Exception exception) {
                failure = exception;
            }
            final var reverse = new ArrayList<>(enabledComponents);
            Collections.reverse(reverse);
            try {
                runPhase(plugin, ComponentPhase.DISABLE, reverse);
            } catch (final Exception exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
            if (failure != null) {
                throw failure;
            }
        } finally {
            executor.close();
        }
        WinterDiagnostics.log(plugin, "Disabled {} components", enabledComponents.size());
        return true;
    }

    private void discoverExtensions(final @NotNull WinterPlugin plugin) {
        ServiceLoader.load(ComponentHandler.class, plugin.getBootClass().getClassLoader())
                .forEach(handler -> handlers.putIfAbsent(handler.getClass(), handler));
        ServiceLoader.load(ComponentInterceptor.class, plugin.getBootClass().getClassLoader())
                .forEach(interceptor -> {
                    interceptors.putIfAbsent(interceptor.getClass(), interceptor);
                    globalInterceptors.add(interceptor.getClass());
                });
    }

    private void registerExplicitHandlers(final @NotNull ComponentDescriptor component) {
        component.handlers().forEach(handler -> handlers.computeIfAbsent(handler, this::createInstance));
    }

    private void registerExplicitInterceptors(final @NotNull ComponentDescriptor component) {
        component
                .interceptors()
                .forEach(interceptor -> interceptors.computeIfAbsent(interceptor, this::createInstance));
    }

    private void injectExtensions(final @NotNull WinterPlugin plugin) {
        handlers.values().forEach(plugin.getInjector()::injectMembers);
        interceptors.values().forEach(plugin.getInjector()::injectMembers);
    }

    private @NotNull List<ComponentHandler> orderedHandlers() {
        return handlers.values().stream()
                .sorted(Comparator.comparingInt(ComponentHandler::order)
                        .thenComparing(handler -> handler.getClass().getName()))
                .toList();
    }

    private @NotNull Collection<ComponentDescriptor> supportedComponents(final @NotNull ComponentHandler handler) {
        return components.stream()
                .filter(component -> supports(handler, component))
                .toList();
    }

    private boolean supports(final @NotNull ComponentHandler handler, final @NotNull ComponentDescriptor component) {
        return component.handlers().contains(handler.getClass()) || handler.supports(component.type());
    }

    private @NotNull List<ComponentInterceptor> selectedInterceptors(final @NotNull ComponentDescriptor component) {
        final var selectedInterceptorTypes = new HashSet<>(globalInterceptors);
        selectedInterceptorTypes.addAll(component.interceptors());
        return selectedInterceptorTypes.stream()
                .map(interceptors::get)
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparingInt(ComponentInterceptor::order)
                        .thenComparing(interceptor -> interceptor.getClass().getName()))
                .toList();
    }

    private void runPhase(
            final @NotNull WinterPlugin plugin,
            final @NotNull ComponentPhase phase,
            final @NotNull List<ComponentDescriptor> ordered)
            throws Exception {
        if (phase == ComponentPhase.DISABLE) {
            CompletionException failure = null;
            for (final var component : ordered) {
                try {
                    executeComponent(plugin, phase, component);
                } catch (final CompletionException exception) {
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
            return;
        }

        final var completion = new LinkedHashMap<Class<?>, CompletableFuture<Void>>();
        for (final var component : ordered) {
            final Runnable lifecycle = () -> executeComponent(plugin, phase, component);
            // Constructors stay on the lifecycle thread: one may create a dependency that is not safe elsewhere.
            if (component.async() && phase != ComponentPhase.INJECTION) {
                final var dependencies = componentDependencies(component, ordered).stream()
                        .map(completion::get)
                        .filter(java.util.Objects::nonNull)
                        .toArray(CompletableFuture[]::new);
                completion.put(
                        component.type(), CompletableFuture.allOf(dependencies).thenRunAsync(lifecycle, executor));
            } else {
                await(completion.values());
                lifecycle.run();
                completion.put(component.type(), CompletableFuture.completedFuture(null));
            }
        }
        await(completion.values());
    }

    private @NotNull Set<Class<?>> componentDependencies(
            final @NotNull ComponentDescriptor component,
            final @NotNull Collection<ComponentDescriptor> allComponents) {
        final var required = new HashSet<>(component.after());
        required.addAll(dependencies.of(component.type()));
        for (final var candidate : allComponents) {
            if (candidate.before().contains(component.type())) {
                required.add(candidate.type());
            }
        }
        return required;
    }

    private void executeComponent(
            final @NotNull WinterPlugin plugin,
            final @NotNull ComponentPhase phase,
            final @NotNull ComponentDescriptor component) {
        final var context = new ComponentContext(plugin, component);
        final var selectedInterceptors = selectedInterceptors(component);

        try {
            for (final var interceptor : selectedInterceptors) {
                interceptor.before(phase, context);
            }
            if (phase == ComponentPhase.INJECTION) {
                context.instance();
            }
            for (final var handler : orderedHandlers()) {
                if (supports(handler, component)) {
                    invoke(handler, phase, context);
                }
            }
            for (var index = selectedInterceptors.size() - 1; index >= 0; index--) {
                selectedInterceptors.get(index).after(phase, context);
            }
        } catch (final Throwable failure) {
            for (final var interceptor : selectedInterceptors) {
                try {
                    interceptor.onFailure(phase, context, failure);
                } catch (final Throwable callbackFailure) {
                    failure.addSuppressed(callbackFailure);
                }
            }
            throw new CompletionException(failure);
        }
    }

    private void invoke(
            final @NotNull ComponentHandler handler,
            final @NotNull ComponentPhase phase,
            final @NotNull ComponentContext context)
            throws Exception {
        switch (phase) {
            case LOAD -> handler.onLoad(context);
            case INJECTION -> handler.onInjection(context);
            case ENABLE -> handler.onEnable(context);
            case DISABLE -> handler.onDisable(context);
        }
    }

    private void await(final @NotNull Collection<CompletableFuture<Void>> futures) throws Exception {
        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        } catch (final CompletionException exception) {
            final var cause = exception.getCause();
            if (cause instanceof final Exception checked) {
                throw checked;
            }
            throw exception;
        }
    }

    private <T> @NotNull T createInstance(final @NotNull Class<T> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (final ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot create component extension " + type.getName(), exception);
        }
    }
}
