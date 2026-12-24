package com.thewinterframework.plugin.module;

import com.google.inject.Module;
import com.thewinterframework.component.annotation.SyncLoading;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.component.meta.SyncLoadingIndex;
import com.thewinterframework.plugin.WinterDiagnostics;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.processor.WinterProcessor;
import com.thewinterframework.processor.wire.WiredClasses;
import com.thewinterframework.utils.graph.DfsGraph;
import com.thewinterframework.wire.condition.Conditions;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** Discovers and executes plugin modules in dependency order. */
public class PluginModuleManager implements Iterable<Class<? extends PluginModule>> {

    private final @NotNull WinterPlugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Map<Class<? extends PluginModule>, PluginModule> registeredModules = new LinkedHashMap<>();
    private final @NotNull DfsGraph<Class<? extends PluginModule>> moduleGraph = new DfsGraph<>();
    private final @NotNull Set<Class<? extends PluginModule>> expandedModules = new HashSet<>();
    private final @NotNull Set<Class<? extends PluginModule>> expandingModules = new HashSet<>();
    private final @NotNull Set<Class<? extends PluginModule>> rejectedModules = new HashSet<>();
    private final @NotNull Set<Class<? extends PluginModule>> loadedModules = ConcurrentHashMap.newKeySet();
    private final @NotNull ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private boolean alreadyLoaded;
    private boolean disabled;

    public PluginModuleManager(final @NotNull WinterPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getSLF4JLogger();
    }

    @SuppressWarnings("unchecked")
    public boolean scanModules() {
        if (alreadyLoaded || disabled) {
            return false;
        }

        try {
            final var providers = WiredClasses.load(WinterProcessor.getModuleProvider(plugin), plugin);
            for (final var provider : providers) {
                if (!registerModule((Class<? extends PluginModule>) provider)) {
                    logger.error("Failed to register module {}", provider.getCanonicalName());
                    return false;
                }
            }
            WinterDiagnostics.log(plugin, "Scanned {} modules", providers.size());
            return true;
        } catch (final Exception exception) {
            logger.error("Failed to scan modules", exception);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public boolean registerModule(final @NotNull Class<? extends PluginModule> moduleType) {
        Objects.requireNonNull(moduleType, "moduleType");
        if (alreadyLoaded || disabled) {
            return false;
        }

        if (rejectedModules.contains(moduleType)) {
            return true;
        }
        var module = registeredModules.get(moduleType);
        if (module == null) {
            final var accepted = matchesConditions(moduleType, Stage.LOAD);
            if (accepted == null) {
                return false;
            }
            if (!accepted) {
                logger.debug("Skipped module {} (condition failed)", moduleType.getName());
                rejectedModules.add(moduleType);
                return true;
            }
            module = createInstance(moduleType);
            if (module == null) {
                return false;
            }
            registeredModules.put(moduleType, module);
            moduleGraph.addNode(moduleType);
        }

        if (expandedModules.contains(moduleType) || !expandingModules.add(moduleType)) {
            return true;
        }

        try {
            for (final var dependency : module.depends(plugin)) {
                if (!registerModule(dependency)) {
                    return registrationFailure(dependency, moduleType);
                }
                if (rejectedModules.contains(dependency)) {
                    logger.error(
                            "Module {} depends on {}, whose condition is false. Give both the same condition",
                            moduleType.getName(),
                            dependency.getName());
                    return false;
                }
                moduleGraph.addAfter(moduleType, dependency);
            }

            for (final var after : module.before(plugin)) {
                if (!registerModule(after)) {
                    return registrationFailure(after, moduleType);
                }
                if (!rejectedModules.contains(after)) {
                    moduleGraph.addBefore(moduleType, after);
                }
            }

            if (ComponentDescriptor.isComponent(moduleType)) {
                final var descriptor = ComponentDescriptor.from(moduleType);
                for (final var dependency : descriptor.after()) {
                    if (PluginModule.class.isAssignableFrom(dependency)) {
                        final var dependencyType = (Class<? extends PluginModule>) dependency;
                        if (!registerModule(dependencyType)) {
                            return registrationFailure(dependencyType, moduleType);
                        }
                        if (!rejectedModules.contains(dependencyType)) {
                            moduleGraph.addAfter(moduleType, dependencyType);
                        }
                    }
                }
                for (final var after : descriptor.before()) {
                    if (PluginModule.class.isAssignableFrom(after)) {
                        final var afterType = (Class<? extends PluginModule>) after;
                        if (!registerModule(afterType)) {
                            return registrationFailure(afterType, moduleType);
                        }
                        if (!rejectedModules.contains(afterType)) {
                            moduleGraph.addBefore(moduleType, afterType);
                        }
                    }
                }
            }

            expandedModules.add(moduleType);
            return true;
        } finally {
            expandingModules.remove(moduleType);
        }
    }

    public boolean loadModules() {
        if (alreadyLoaded || disabled) {
            return false;
        }
        try {
            if (!runModules(ModulePhase.LOAD, orderedModules())) {
                disableModules();
                return false;
            }
        } catch (final IllegalStateException exception) {
            logger.error("Cannot resolve module order", exception);
            disableModules();
            return false;
        }
        alreadyLoaded = true;
        return true;
    }

    public boolean injectModules() {
        if (!alreadyLoaded || disabled) {
            return false;
        }
        final var start = System.currentTimeMillis();
        for (final var moduleType : orderedModules()) {
            plugin.getInjector().injectMembers(registeredModules.get(moduleType));
        }
        WinterDiagnostics.log(plugin, "Injected modules in {}ms", System.currentTimeMillis() - start);
        return true;
    }

    public boolean enableModules() {
        if (!alreadyLoaded || disabled) {
            return false;
        }
        final var enabled = new ArrayList<Class<? extends PluginModule>>();
        for (final var moduleType : orderedModules()) {
            final var accepted = matchesConditions(moduleType, Stage.ENABLE);
            if (accepted == null) {
                return false;
            }
            if (accepted) {
                enabled.add(moduleType);
            } else {
                logger.debug("Skipped enabling module {} (condition failed)", moduleType.getName());
            }
        }
        return runModules(ModulePhase.ENABLE, enabled);
    }

    /** Returns {@code null}, after logging why, when a condition cannot be evaluated. */
    private @Nullable Boolean matchesConditions(
            final @NotNull Class<? extends PluginModule> moduleType, final @NotNull Stage stage) {
        try {
            final var injector = stage == Stage.LOAD ? null : plugin.getInjector();
            return Conditions.match(moduleType, new ConditionContext(plugin, moduleType, stage), injector);
        } catch (final Exception exception) {
            logger.error("Failed to evaluate the conditions of module {}", moduleType.getName(), exception);
            return null;
        }
    }

    public boolean disableModules() {
        if (disabled) {
            return true;
        }
        disabled = true;
        try {
            if (loadedModules.isEmpty()) {
                return true;
            }
            final var reverse = new ArrayList<>(orderedModules());
            Collections.reverse(reverse);
            reverse.removeIf(type -> !loadedModules.contains(type));
            return runModules(ModulePhase.DISABLE, reverse);
        } finally {
            executor.close();
        }
    }

    public boolean isRegistered(final @NotNull Class<? extends PluginModule> type) {
        return registeredModules.containsKey(type);
    }

    @Nullable
    public <T extends PluginModule> T getModule(final @NotNull Class<T> type) {
        return type.cast(registeredModules.get(type));
    }

    public @NotNull Set<Module> asGuiceModules() {
        final Set<Module> modules = new LinkedHashSet<>();
        for (final var type : orderedModules()) {
            modules.add(registeredModules.get(type));
        }
        return Collections.unmodifiableSet(modules);
    }

    @NotNull
    @Override
    public Iterator<Class<? extends PluginModule>> iterator() {
        return orderedModules().iterator();
    }

    private @NotNull List<Class<? extends PluginModule>> orderedModules() {
        return moduleGraph.ordered(Comparator.comparingInt(this::moduleOrder).thenComparing(Class::getName));
    }

    private int moduleOrder(final @NotNull Class<? extends PluginModule> type) {
        return ComponentDescriptor.isComponent(type)
                ? ComponentDescriptor.from(type).order()
                : 0;
    }

    private boolean isAsync(final @NotNull Class<? extends PluginModule> type) {
        if (type.isAnnotationPresent(SyncLoading.class) || SyncLoadingIndex.contains(type)) {
            return false;
        }
        return !ComponentDescriptor.isComponent(type)
                || ComponentDescriptor.from(type).async();
    }

    private boolean runModules(
            final @NotNull ModulePhase phase, final @NotNull List<Class<? extends PluginModule>> ordered) {
        final var start = System.currentTimeMillis();
        if (phase == ModulePhase.DISABLE) {
            boolean successful = true;
            for (final var moduleType : ordered) {
                try {
                    if (!invokeModule(phase, moduleType)) {
                        successful = false;
                    }
                } catch (final RuntimeException exception) {
                    logger.error("Failed to disable module {}", moduleType.getName(), exception);
                    successful = false;
                }
            }
            WinterDiagnostics.log(plugin, "{} modules in {}ms", phase.pastTense, System.currentTimeMillis() - start);
            return successful;
        }
        final var completion = new HashMap<Class<? extends PluginModule>, CompletableFuture<Boolean>>();

        try {
            for (final var moduleType : ordered) {
                final var dependencies = moduleGraph.dependenciesOf(moduleType).stream()
                        .map(completion::get)
                        .filter(java.util.Objects::nonNull)
                        .toArray(CompletableFuture[]::new);
                final var ready = CompletableFuture.allOf(dependencies);
                final CompletableFuture<Boolean> result;
                if (isAsync(moduleType) && phase != ModulePhase.DISABLE) {
                    result = ready.thenApplyAsync(
                            unused -> dependenciesSucceeded(dependencies) && invokeModuleSafely(phase, moduleType),
                            executor);
                } else {
                    CompletableFuture.allOf(completion.values().toArray(CompletableFuture[]::new))
                            .join();
                    result = CompletableFuture.completedFuture(
                            dependenciesSucceeded(dependencies) && invokeModuleSafely(phase, moduleType));
                }
                completion.put(moduleType, result);
            }

            final var successful = CompletableFuture.allOf(completion.values().toArray(CompletableFuture[]::new))
                    .thenApply(unused -> completion.values().stream().allMatch(CompletableFuture::join))
                    .join();
            WinterDiagnostics.log(plugin, "{} modules in {}ms", phase.pastTense, System.currentTimeMillis() - start);
            return successful;
        } catch (final CompletionException exception) {
            logger.error("Failed to {} modules", phase.action, exception.getCause());
            return false;
        }
    }

    private boolean dependenciesSucceeded(final CompletableFuture<?> @NotNull [] dependencies) {
        for (final var dependency : dependencies) {
            if (!Boolean.TRUE.equals(dependency.join())) {
                return false;
            }
        }
        return true;
    }

    private boolean invokeModule(
            final @NotNull ModulePhase phase, final @NotNull Class<? extends PluginModule> moduleType) {
        final var module = registeredModules.get(moduleType);
        if (module == null) {
            throw new IllegalStateException("Module not registered: " + moduleType.getName());
        }

        try {
            final var successful = switch (phase) {
                case LOAD -> module.onLoad(plugin);
                case ENABLE -> module.onEnable(plugin);
                case DISABLE -> module.onDisable(plugin);
            };
            if (successful) {
                if (phase == ModulePhase.LOAD) {
                    loadedModules.add(moduleType);
                }
                WinterDiagnostics.log(plugin, "Module '{}' {}", moduleType.getSimpleName(), phase.pastTense);
            } else {
                logger.error("Module '{}' failed to {}", moduleType.getSimpleName(), phase.action);
            }
            return successful;
        } catch (final Exception exception) {
            throw new CompletionException("Failed to " + phase.action + " module " + moduleType.getName(), exception);
        }
    }

    private boolean invokeModuleSafely(
            final @NotNull ModulePhase phase, final @NotNull Class<? extends PluginModule> moduleType) {
        try {
            return invokeModule(phase, moduleType);
        } catch (final RuntimeException exception) {
            logger.error("Failed to {} module {}", phase.action, moduleType.getName(), exception);
            return false;
        }
    }

    private boolean registrationFailure(
            final @NotNull Class<? extends PluginModule> dependency,
            final @NotNull Class<? extends PluginModule> owner) {
        logger.error(
                "Failed to register module {} required by {}", dependency.getCanonicalName(), owner.getCanonicalName());
        return false;
    }

    private <T> @Nullable T createInstance(final @NotNull Class<T> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (final Exception exception) {
            logger.error("Failed to create module {}", type.getName(), exception);
            return null;
        }
    }

    private enum ModulePhase {
        LOAD("load", "loaded"),
        ENABLE("enable", "enabled"),
        DISABLE("disable", "disabled");

        private final @NotNull String action;
        private final @NotNull String pastTense;

        ModulePhase(final @NotNull String action, final @NotNull String pastTense) {
            this.action = action;
            this.pastTense = pastTense;
        }
    }
}
