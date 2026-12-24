package com.thewinterframework.wire.module;

import com.google.inject.Injector;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.PluginModule;
import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.processor.clazz.ClassWireProcessor;
import com.thewinterframework.processor.wire.ClassListWire;
import com.thewinterframework.processor.wire.WiredClasses;
import com.thewinterframework.wire.condition.Conditions;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Base for a module that runs its own work for every class with an annotation, listed by a {@link ClassWireProcessor}.
 * To add behavior to components instead, implement a {@link com.thewinterframework.component.handler.ComponentHandler}.
 */
public abstract class AbstractProcessorModule implements PluginModule {

    protected final @NotNull Set<Class<?>> activeComponents = new LinkedHashSet<>();
    protected final @NotNull Set<Class<?>> enabledComponents = new LinkedHashSet<>();
    protected final @NotNull Class<? extends Annotation> moduleAnnotation;
    protected @Nullable ClassListWire wire;

    public AbstractProcessorModule(final @NotNull Class<? extends Annotation> moduleAnnotation) {
        this.moduleAnnotation = moduleAnnotation;
    }

    protected void initWire(final @NotNull WinterPlugin plugin) throws Exception {
        if (wire != null) {
            return;
        }

        this.wire = WiredClasses.open(plugin, ClassWireProcessor.canonicalWiredClassName(plugin, moduleAnnotation));
    }

    protected boolean evaluateConditions(
            final @NotNull AnnotatedElement componentClass,
            final @NotNull Stage targetStage,
            final @NotNull ConditionContext context,
            final @Nullable Injector injector)
            throws Exception {
        return Conditions.match(componentClass, context, injector);
    }

    protected void registerComponent(final @NotNull WinterPlugin plugin, final @NotNull Class<?> componentClass)
            throws Exception {}

    protected void enableComponent(final @NotNull WinterPlugin plugin, final @NotNull Class<?> componentClass)
            throws Exception {}

    protected void disableComponent(final @NotNull WinterPlugin plugin, final @NotNull Class<?> componentClass)
            throws Exception {}

    @Override
    public boolean onLoad(final @NotNull WinterPlugin plugin) throws Exception {
        final var start = System.currentTimeMillis();
        initWire(plugin);

        for (final var componentClass : WiredClasses.load(wire, plugin)) {
            final var loadContext = new ConditionContext(plugin, componentClass, Stage.LOAD);

            if (evaluateConditions(componentClass, Stage.LOAD, loadContext, null)) {
                registerComponent(plugin, componentClass);
                activeComponents.add(componentClass);
            } else {
                plugin.getSLF4JLogger().debug("Skipped LOAD (Condition failed) for {}", componentClass.getSimpleName());
            }
        }

        plugin.getSLF4JLogger()
                .debug(
                        "Loaded {} {} components in {}ms",
                        activeComponents.size(),
                        moduleAnnotation.getSimpleName(),
                        System.currentTimeMillis() - start);
        return true;
    }

    @Override
    public boolean onEnable(final @NotNull WinterPlugin plugin) throws Exception {
        final var start = System.currentTimeMillis();
        var enabledCount = 0;

        for (final var componentClass : activeComponents) {
            final var enableContext = new ConditionContext(plugin, componentClass, Stage.ENABLE);

            if (evaluateConditions(componentClass, Stage.ENABLE, enableContext, plugin.getInjector())) {
                enableComponent(plugin, componentClass);
                enabledComponents.add(componentClass);
                enabledCount++;
            } else {
                plugin.getSLF4JLogger()
                        .debug("Skipped ENABLE (Condition failed) for {}", componentClass.getSimpleName());
            }
        }

        plugin.getSLF4JLogger()
                .debug(
                        "Enabled {} {} components in {}ms",
                        enabledCount,
                        moduleAnnotation.getSimpleName(),
                        System.currentTimeMillis() - start);
        return true;
    }

    @Override
    public boolean onDisable(final @NotNull WinterPlugin plugin) throws Exception {
        final var start = System.currentTimeMillis();
        final var reverse = new ArrayList<>(enabledComponents);
        Collections.reverse(reverse);
        Exception failure = null;
        for (final var componentClass : reverse) {
            try {
                disableComponent(plugin, componentClass);
            } catch (final Exception exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }

        enabledComponents.clear();
        activeComponents.clear();
        plugin.getSLF4JLogger()
                .debug(
                        "Disabled {} {} components in {}ms",
                        reverse.size(),
                        moduleAnnotation.getSimpleName(),
                        System.currentTimeMillis() - start);
        if (failure != null) {
            throw failure;
        }
        return true;
    }
}
