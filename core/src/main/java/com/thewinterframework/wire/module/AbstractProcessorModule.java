package com.thewinterframework.wire.module;

import static java.lang.Class.forName;

import com.google.inject.Injector;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.processor.clazz.ClassWireProcessor;
import com.thewinterframework.processor.module.ProcessorModule;
import com.thewinterframework.processor.wire.ClassListWire;
import com.thewinterframework.wire.condition.annotation.Requires;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractProcessorModule implements ProcessorModule {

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

        final var wiredClass = forName(
                ClassWireProcessor.canonicalWiredClassName(plugin, moduleAnnotation),
                true,
                plugin.getClass().getClassLoader());
        this.wire = wiredClass
                .asSubclass(ClassListWire.class)
                .getDeclaredConstructor()
                .newInstance();
    }

    protected boolean evaluateConditions(
            final @NotNull AnnotatedElement componentClass,
            final @NotNull Stage targetStage,
            final @NotNull ConditionContext context,
            final @Nullable Injector injector)
            throws Exception {
        for (final var annotation : componentClass.getAnnotations()) {
            final var conditional = annotation.annotationType().getAnnotation(Requires.class);
            if (conditional != null) {
                final var componentClazz = conditional.value();
                final var conditionEvaluator = targetStage == Stage.LOAD
                        ? componentClazz.getDeclaredConstructor().newInstance()
                        : injector.getInstance(componentClazz);

                if (conditionEvaluator.appliesTo(targetStage)) {
                    if (!conditionEvaluator.matches(context, annotation)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Checks whether a component has a condition that is evaluated at a stage. */
    protected static boolean hasCondition(final @NotNull Class<?> componentClass, final @NotNull Stage stage) {
        for (final var annotation : componentClass.getAnnotations()) {
            final var conditional = annotation.annotationType().getAnnotation(Requires.class);
            if (conditional == null) {
                continue;
            }
            try {
                if (conditional.value().getDeclaredConstructor().newInstance().appliesTo(stage)) {
                    return true;
                }
            } catch (final ReflectiveOperationException exception) {
                throw new IllegalStateException(
                        "Cannot create condition " + conditional.value().getName(), exception);
            }
        }
        return false;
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

        for (final var componentClass : wire.getWiredClasses()) {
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
