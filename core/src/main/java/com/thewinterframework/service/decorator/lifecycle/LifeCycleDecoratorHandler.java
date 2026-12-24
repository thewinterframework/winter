package com.thewinterframework.service.decorator.lifecycle;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.thewinterframework.component.decorator.ComponentDecoratorHandler;
import com.thewinterframework.component.meta.ComponentDependencies;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.service.meta.lifecycle.LifeCycleMethod;
import com.thewinterframework.service.meta.lifecycle.ReflectLifeCycleMethod;
import com.thewinterframework.service.meta.lifecycle.RunnableLifeCycleMethod;
import com.thewinterframework.utils.graph.DfsGraph;
import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;
import java.lang.annotation.Annotation;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Runs annotated component methods. Explicit {@code before}/{@code after} edges and component order both apply, and
 * only components that reached ENABLE take part.
 */
public abstract class LifeCycleDecoratorHandler<A extends Annotation> implements ComponentDecoratorHandler<A> {

    protected final @NotNull Multimap<Class<?>, LifeCycleMethod> lifeCycleMethodsByService = HashMultimap.create();
    protected final @NotNull DfsGraph<LifeCycleMethod> graph = new DfsGraph<>();
    private final @NotNull Map<Class<?>, Integer> enabledPositions = new HashMap<>();
    private boolean enabledKnown;

    @Override
    public final void onDiscover(final @NotNull Class<?> service, final @NotNull AnnotatedMethodHandle<A> method) {
        final var reflect = new ReflectLifeCycleMethod(
                service,
                method,
                extractBeforeAnnotations(method.annotation()),
                extractAfterAnnotations(method.annotation()));
        lifeCycleMethodsByService.put(service, reflect);
    }

    @Override
    public final void onPluginLoad(final @NotNull WinterPlugin plugin) {
        for (final var lifeCycleMethod : lifeCycleMethodsByService.values()) {
            graph.addNode(lifeCycleMethod);
            for (final var beforeService : lifeCycleMethod.before()) {
                for (final var beforeMethod : lifeCycleMethodsByService.get(beforeService)) {
                    graph.addBefore(lifeCycleMethod, beforeMethod);
                }
            }
            for (final var afterService : lifeCycleMethod.after()) {
                for (final var afterMethod : lifeCycleMethodsByService.get(afterService)) {
                    graph.addAfter(lifeCycleMethod, afterMethod);
                }
            }
        }
    }

    @Override
    public final void onComponentsEnabled(
            final @NotNull List<@NotNull ComponentDescriptor> enabled,
            final @NotNull ComponentDependencies dependencies) {
        enabledPositions.clear();
        enabledKnown = true;
        for (var index = 0; index < enabled.size(); index++) {
            final var component = enabled.get(index);
            enabledPositions.put(component.type(), reversed() ? -index : index);
            component.after().forEach(dependency -> addComponentEdge(dependency, component.type(), graph::addAfter));
            component.before().forEach(dependent -> addComponentEdge(component.type(), dependent, graph::addAfter));
        }
        // Last, so that explicit order wins over an injected dependency that contradicts it.
        for (final var component : enabled) {
            dependencies
                    .of(component.type())
                    .forEach(dependency -> addComponentEdge(dependency, component.type(), graph::addAfterUnlessCycle));
        }
        // A cycle must stop startup; found at shutdown, it would leave every component open.
        orderedMethods();
    }

    private void addComponentEdge(
            final @NotNull Class<?> first,
            final @NotNull Class<?> second,
            final @NotNull BiConsumer<LifeCycleMethod, LifeCycleMethod> addAfter) {
        final var earlier = reversed() ? second : first;
        final var later = reversed() ? first : second;
        for (final var laterMethod : lifeCycleMethodsByService.get(later)) {
            for (final var earlierMethod : lifeCycleMethodsByService.get(earlier)) {
                addAfter.accept(laterMethod, earlierMethod);
            }
        }
    }

    /** Whether methods run in the opposite of component order, as teardown does. */
    protected boolean reversed() {
        return false;
    }

    /**
     * Executes the lifecycle methods in order and stops at the first failure.
     *
     * @param plugin The plugin
     * @return The result of the execution
     */
    public @NotNull LifeCycleResult execute(final @NotNull WinterPlugin plugin) {
        try {
            for (final var method : orderedMethods()) {
                invoke(method, plugin);
            }
        } catch (final RuntimeException failure) {
            return new LifeCycleResult(false, failure);
        }
        return new LifeCycleResult(true, null);
    }

    /** Returns the methods that take part, in execution order. */
    protected final @NotNull List<@NotNull LifeCycleMethod> orderedMethods() {
        final var order = Comparator.<LifeCycleMethod>comparingInt(this::position)
                .thenComparing(method -> method.service().getName())
                .thenComparing(LifeCycleDecoratorHandler::describe);
        return graph.ordered(order).stream().filter(this::takesPart).toList();
    }

    private boolean takesPart(final @NotNull LifeCycleMethod method) {
        return method instanceof RunnableLifeCycleMethod
                || enabledPositions.containsKey(method.service())
                || !enabledKnown && !requiresEnabledComponents();
    }

    /** Whether nothing runs until the enabled components are known. Without it, every discovered method runs. */
    protected boolean requiresEnabledComponents() {
        return true;
    }

    private int position(final @NotNull LifeCycleMethod method) {
        if (method instanceof RunnableLifeCycleMethod) {
            return Integer.MAX_VALUE;
        }
        return enabledPositions.getOrDefault(method.service(), 0);
    }

    /**
     * Invokes one lifecycle method.
     *
     * @throws IllegalStateException naming the method, if it fails
     */
    protected final void invoke(final @NotNull LifeCycleMethod lifeCycleMethod, final @NotNull WinterPlugin plugin) {
        try {
            switch (lifeCycleMethod) {
                case final ReflectLifeCycleMethod reflect ->
                    reflect.method().invoke(reflect.service(), plugin.getInjector());
                case final RunnableLifeCycleMethod runnable -> runnable.method().run();
                default -> throw new IllegalArgumentException("Unsupported lifecycle method " + lifeCycleMethod);
            }
        } catch (final Throwable failure) {
            throw new IllegalStateException("Lifecycle method " + describe(lifeCycleMethod) + " failed", failure);
        }
    }

    private static @NotNull String describe(final @NotNull LifeCycleMethod method) {
        final var name = method.service().getName();
        return method instanceof final ReflectLifeCycleMethod reflect
                ? name + "#" + reflect.method().reflect().getName()
                : name;
    }

    public record LifeCycleResult(boolean result, @Nullable Throwable throwable) {}

    protected abstract Class<?> @NotNull [] extractAfterAnnotations(final @NotNull A annotation);

    protected abstract Class<?> @NotNull [] extractBeforeAnnotations(final @NotNull A annotation);
}
