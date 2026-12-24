package com.thewinterframework.component;

import com.google.inject.Binder;
import com.google.inject.Binding;
import com.google.inject.ConfigurationException;
import com.google.inject.ImplementedBy;
import com.google.inject.Key;
import com.google.inject.Module;
import com.google.inject.ProvidedBy;
import com.google.inject.Provider;
import com.google.inject.TypeLiteral;
import com.google.inject.spi.Dependency;
import com.google.inject.spi.Element;
import com.google.inject.spi.HasDependencies;
import com.google.inject.spi.InjectionPoint;
import com.google.inject.spi.PrivateElements;
import com.google.inject.util.Types;
import com.thewinterframework.component.decorator.ComponentDecorator;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.utils.reflect.Reflections;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import org.jetbrains.annotations.NotNull;

/**
 * Binds what no module bound: an interface to the only component that implements it, and {@code Set<T>} to every
 * component that implements {@code T}.
 */
final class InterfaceBindings implements Module {
    /** Types of these packages say what a component can do, not which service it is. */
    private static final @NotNull List<String> IGNORED_PACKAGES =
            List.of("java.", "javax.", "jakarta.", "com.google.inject.");

    private final @NotNull WinterPlugin plugin;
    private final @NotNull ComponentModule components;
    private final @NotNull List<Element> declared;

    InterfaceBindings(
            final @NotNull WinterPlugin plugin,
            final @NotNull ComponentModule components,
            final @NotNull List<Element> declared) {
        this.plugin = plugin;
        this.components = components;
        this.declared = declared;
    }

    @Override
    public void configure(final @NotNull Binder binder) {
        final var bound = declaredKeys();
        implementations().forEach((contract, candidates) -> {
            if (!bound.contains(Key.get(contract))) {
                bindContract(binder, contract, candidates);
            }
            bindSet(binder, contract, candidates, bound);
        });
        // A set may have no implementation, for example when every plugin that one requires is missing.
        for (final var contract : requestedSets()) {
            bindSet(binder, contract, List.of(), bound);
        }
    }

    private @NotNull Set<Key<?>> declaredKeys() {
        final var keys = new HashSet<Key<?>>();
        for (final var element : declared) {
            if (element instanceof final Binding<?> binding) {
                keys.add(binding.getKey());
            } else if (element instanceof final PrivateElements environment) {
                keys.addAll(environment.getExposedKeys());
            }
        }
        return keys;
    }

    private @NotNull Map<TypeLiteral<?>, List<ComponentDescriptor>> implementations() {
        final var implementations = new LinkedHashMap<TypeLiteral<?>, List<ComponentDescriptor>>();
        for (final var component : components.components()) {
            for (final var contract : contracts(component.type())) {
                implementations
                        .computeIfAbsent(contract, unused -> new ArrayList<>())
                        .add(component);
            }
        }
        return implementations;
    }

    private static @NotNull Collection<TypeLiteral<?>> contracts(final @NotNull Class<?> component) {
        final var contracts = new LinkedHashMap<Class<?>, TypeLiteral<?>>();
        final var pending = new ArrayDeque<Class<?>>();
        pending.add(component);
        while (!pending.isEmpty()) {
            final var type = pending.remove();
            if (type.isInterface() && isContract(type)) {
                final var contract = TypeLiteral.get(component).getSupertype(type);
                if (isFullySpecified(contract.getType())) {
                    contracts.put(type, contract);
                }
            }
            pending.addAll(Arrays.asList(type.getInterfaces()));
            if (type.getSuperclass() != null) {
                pending.add(type.getSuperclass());
            }
        }
        return contracts.values();
    }

    private static boolean isContract(final @NotNull Class<?> type) {
        return IGNORED_PACKAGES.stream().noneMatch(type.getName()::startsWith);
    }

    private static boolean isFullySpecified(final @NotNull Type type) {
        if (type instanceof TypeVariable<?>) {
            return false;
        }
        return !(type instanceof final ParameterizedType parameterized)
                || Arrays.stream(parameterized.getActualTypeArguments()).allMatch(InterfaceBindings::isFullySpecified);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void bindContract(
            final @NotNull Binder binder,
            final @NotNull TypeLiteral<?> contract,
            final @NotNull List<ComponentDescriptor> candidates) {
        final var type = contract.getRawType();
        if (type.isAnnotationPresent(ImplementedBy.class) || type.isAnnotationPresent(ProvidedBy.class)) {
            return;
        }
        if (candidates.size() == 1) {
            binder.bind((TypeLiteral) contract).to(candidates.getFirst().type());
            return;
        }
        // Fails only if something asks for the interface; many are never injected.
        binder.bind((TypeLiteral) contract)
                .toProvider(new ComponentProviders.Single(plugin, components, contract, candidates));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void bindSet(
            final @NotNull Binder binder,
            final @NotNull TypeLiteral<?> contract,
            final @NotNull List<ComponentDescriptor> candidates,
            final @NotNull Set<Key<?>> bound) {
        final var key = Key.get(Types.setOf(contract.getType()));
        if (bound.add(key)) {
            binder.bind((Key) key).toProvider(new ComponentProviders.All(plugin, components, contract, candidates));
        }
    }

    private @NotNull Set<TypeLiteral<?>> requestedSets() {
        final var requested = new HashSet<TypeLiteral<?>>();
        final var visited = new HashSet<Key<?>>();
        final var pending = new ArrayDeque<Key<?>>();
        for (final var component : components.components()) {
            pending.add(Key.get(component.type()));
            decoratedMethodKeys(component.type(), pending);
        }
        for (final var element : declared) {
            if (element instanceof final HasDependencies dependent) {
                addKeys(dependent.getDependencies(), pending);
            }
        }
        while (!pending.isEmpty()) {
            final var key = pending.remove();
            if (!visited.add(key) || key.getAnnotationType() != null) {
                continue;
            }
            final var type = key.getTypeLiteral().getRawType();
            if (type == Set.class || type == Provider.class) {
                if (key.getTypeLiteral().getType() instanceof final ParameterizedType parameterized
                        && isFullySpecified(parameterized)) {
                    final var argument = TypeLiteral.get(parameterized.getActualTypeArguments()[0]);
                    if (type == Provider.class) {
                        pending.add(Key.get(argument));
                    } else if (argument.getRawType().isInterface() && isContract(argument.getRawType())) {
                        requested.add(argument);
                    }
                }
            } else if (!type.isInterface() && !Modifier.isAbstract(type.getModifiers()) && isContract(type)) {
                addInjectionPoints(key.getTypeLiteral(), pending);
            }
        }
        return requested;
    }

    private static void decoratedMethodKeys(final @NotNull Class<?> component, final @NotNull Queue<Key<?>> keys) {
        try {
            Reflections.findMethodsWith(component, ComponentDecorator.class)
                    .forEach(method -> keys.addAll(method.parameters()));
        } catch (final ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot read the methods of " + component.getName(), exception);
        }
    }

    private static void addInjectionPoints(final @NotNull TypeLiteral<?> type, final @NotNull Queue<Key<?>> keys) {
        try {
            addKeys(InjectionPoint.forConstructorOf(type).getDependencies(), keys);
            InjectionPoint.forInstanceMethodsAndFields(type).forEach(point -> addKeys(point.getDependencies(), keys));
        } catch (final ConfigurationException ignored) {
            // Not injectable. Guice reports it, with the path that leads to it, if something needs the class.
        }
    }

    private static void addKeys(
            final @NotNull Collection<Dependency<?>> dependencies, final @NotNull Queue<Key<?>> keys) {
        dependencies.forEach(dependency -> keys.add(dependency.getKey()));
    }
}
