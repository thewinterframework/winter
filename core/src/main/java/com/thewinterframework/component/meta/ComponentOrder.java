package com.thewinterframework.component.meta;

import com.thewinterframework.utils.graph.DfsGraph;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** Resolves deterministic component order from priorities and dependency edges. */
public final class ComponentOrder {

    private static final @NotNull Comparator<ComponentDescriptor> FALLBACK_ORDER = Comparator.comparingInt(
                    ComponentDescriptor::order)
            .thenComparing(descriptor -> descriptor.type().getName());

    private ComponentOrder() {}

    /**
     * Orders components by their explicit edges, then by priority and class name.
     *
     * @param components the components
     * @return the ordered components
     * @throws IllegalArgumentException when a component is repeated
     * @throws IllegalStateException when the edges form a cycle
     */
    public static @NotNull List<ComponentDescriptor> resolve(
            final @NotNull Collection<ComponentDescriptor> components) {
        final var byType = new HashMap<Class<?>, ComponentDescriptor>();
        for (final var component : components) {
            if (byType.putIfAbsent(component.type(), component) != null) {
                throw new IllegalArgumentException(
                        "Duplicate component: " + component.type().getName());
            }
        }
        return graph(components).ordered(Comparator.comparing(byType::get, FALLBACK_ORDER)).stream()
                .map(byType::get)
                .toList();
    }

    /** Creates a graph with the explicit edges between the given components. Edges to other classes are ignored. */
    static @NotNull DfsGraph<Class<?>> graph(final @NotNull Collection<ComponentDescriptor> components) {
        final var types = components.stream().map(ComponentDescriptor::type).collect(Collectors.toSet());
        final var graph = new DfsGraph<Class<?>>();
        types.forEach(graph::addNode);
        for (final var component : components) {
            component.after().stream()
                    .filter(types::contains)
                    .forEach(dependency -> graph.addAfter(component.type(), dependency));
            component.before().stream()
                    .filter(types::contains)
                    .forEach(dependent -> graph.addBefore(component.type(), dependent));
        }
        return graph;
    }
}
