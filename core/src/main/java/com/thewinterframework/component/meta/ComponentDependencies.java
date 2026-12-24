package com.thewinterframework.component.meta;

import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.Provider;
import com.google.inject.spi.HasDependencies;
import com.google.inject.spi.InstanceBinding;
import com.google.inject.spi.LinkedKeyBinding;
import com.thewinterframework.utils.graph.DfsGraph;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Unmodifiable;

/**
 * The components that each component receives by injection, directly or through other bindings.
 *
 * <p>An injected {@code Provider<T>} does not count: it is resolved later, so it says nothing about startup order.
 */
public final class ComponentDependencies {
    /** Knows no dependencies; used until the injector exists. */
    public static final @NotNull ComponentDependencies NONE = new ComponentDependencies(Map.of());

    private final @NotNull Map<Class<?>, Set<Class<?>>> dependencies;

    private ComponentDependencies(final @NotNull Map<Class<?>, Set<Class<?>>> dependencies) {
        this.dependencies = dependencies;
    }

    /**
     * Reads the dependencies from the injector, without creating any instance.
     *
     * @param injector the plugin injector
     * @param components the components to relate
     * @return the dependencies between those components
     */
    public static @NotNull ComponentDependencies resolve(
            final @NotNull Injector injector, final @NotNull Collection<ComponentDescriptor> components) {
        final var types = new HashSet<Class<?>>();
        components.forEach(component -> types.add(component.type()));

        final var dependencies = new HashMap<Class<?>, Set<Class<?>>>();
        for (final var type : types) {
            dependencies.put(type, Collections.unmodifiableSet(reachable(injector, type, types)));
        }
        return new ComponentDependencies(dependencies);
    }

    /**
     * Returns the components that a component needs.
     *
     * @param component the component type
     * @return its dependencies, without the component itself
     */
    @Unmodifiable
    public @NotNull Set<Class<?>> of(final @NotNull Class<?> component) {
        return dependencies.getOrDefault(component, Set.of());
    }

    /**
     * Moves every component after its dependencies and otherwise keeps the given order. {@code @LoadAfter} and
     * {@code @LoadBefore} win over a dependency that contradicts them.
     *
     * @param components the components, in component order
     * @return the ordered components
     */
    public @NotNull List<@NotNull ComponentDescriptor> order(
            final @NotNull List<@NotNull ComponentDescriptor> components) {
        final var byType = new HashMap<Class<?>, ComponentDescriptor>();
        final var positions = new HashMap<Class<?>, Integer>();
        final var graph = new DfsGraph<Class<?>>();
        for (final var component : components) {
            byType.put(component.type(), component);
            positions.put(component.type(), positions.size());
            graph.addNode(component.type());
        }
        for (final var component : components) {
            component.after().stream()
                    .filter(byType::containsKey)
                    .forEach(dependency -> graph.addAfter(component.type(), dependency));
            component.before().stream()
                    .filter(byType::containsKey)
                    .forEach(dependent -> graph.addBefore(component.type(), dependent));
        }
        for (final var component : components) {
            of(component.type()).stream()
                    .filter(byType::containsKey)
                    .forEach(dependency -> graph.addAfterUnlessCycle(component.type(), dependency));
        }
        return graph.ordered(Comparator.comparingInt(positions::get)).stream()
                .map(byType::get)
                .toList();
    }

    private static @NotNull Set<Class<?>> reachable(
            final @NotNull Injector injector, final @NotNull Class<?> component, final @NotNull Set<Class<?>> types) {
        final var found = new LinkedHashSet<Class<?>>();
        final var visited = new HashSet<Key<?>>();
        final var pending = new ArrayDeque<Key<?>>();
        pending.add(Key.get(component));
        while (!pending.isEmpty()) {
            final var key = pending.remove();
            final var type = key.getTypeLiteral().getRawType();
            if (Provider.class.isAssignableFrom(type) && type.isInterface() || !visited.add(key)) {
                continue;
            }
            if (key.getAnnotationType() == null && type != component && types.contains(type)) {
                found.add(type);
            }
            pending.addAll(directDependencies(injector, key));
        }
        return found;
    }

    private static @NotNull List<@NotNull Key<?>> directDependencies(
            final @NotNull Injector injector, final @NotNull Key<?> key) {
        final var binding = injector.getExistingBinding(key);
        // Instances exist before any component. The plugin is one, and it may inject components itself.
        if (binding == null || binding instanceof InstanceBinding<?>) {
            return List.of();
        }
        if (binding instanceof final LinkedKeyBinding<?> linked) {
            return List.of(linked.getLinkedKey());
        }
        if (binding instanceof final HasDependencies dependent) {
            return dependent.getDependencies().stream()
                    .<Key<?>>map(dependency -> dependency.getKey())
                    .toList();
        }
        return List.of();
    }
}
