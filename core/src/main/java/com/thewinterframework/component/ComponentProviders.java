package com.thewinterframework.component;

import com.google.inject.Inject;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.ProvisionException;
import com.google.inject.TypeLiteral;
import com.google.inject.spi.Dependency;
import com.google.inject.spi.ProviderWithDependencies;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.wire.condition.Conditions;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;

/** Providers that choose among the components that implement an interface, without the disabled ones. */
abstract class ComponentProviders<T> implements ProviderWithDependencies<T> {
    private final @NotNull WinterPlugin plugin;
    private final @NotNull ComponentModule components;
    private final @NotNull TypeLiteral<?> contract;
    private final @NotNull List<ComponentDescriptor> candidates;

    // Guice creates the injector after this provider, so it cannot use constructor injection.
    @Inject
    private @NotNull Injector injector;

    private ComponentProviders(
            final @NotNull WinterPlugin plugin,
            final @NotNull ComponentModule components,
            final @NotNull TypeLiteral<?> contract,
            final @NotNull List<ComponentDescriptor> candidates) {
        this.plugin = plugin;
        this.components = components;
        this.contract = contract;
        this.candidates = List.copyOf(candidates);
    }

    @Override
    public final @NotNull Set<Dependency<?>> getDependencies() {
        return candidates.stream()
                .map(candidate -> Dependency.get(Key.get(candidate.type())))
                .collect(Collectors.toUnmodifiableSet());
    }

    final @NotNull TypeLiteral<?> contract() {
        return contract;
    }

    final @NotNull Object instance(final @NotNull ComponentDescriptor component) {
        return injector.getInstance(component.type());
    }

    final @NotNull List<ComponentDescriptor> enabled() {
        return candidates.stream().filter(this::isEnabled).toList();
    }

    private boolean isEnabled(final @NotNull ComponentDescriptor component) {
        final var known = components.isEnabled(component);
        if (known != null) {
            return known;
        }
        // Something was injected before ENABLE, where Winter evaluates conditions.
        try {
            final var context = new ConditionContext(plugin, component.type(), Stage.ENABLE);
            return Conditions.match(component.type(), context, injector);
        } catch (final Exception exception) {
            throw new ProvisionException(
                    "The condition of " + component.type().getName()
                            + " cannot be evaluated while components are being created. Inject a Provider and read it from @OnEnable",
                    exception);
        }
    }

    /** Provides the only enabled implementation, or explains why there is no single one. */
    static final class Single extends ComponentProviders<Object> {
        Single(
                final @NotNull WinterPlugin plugin,
                final @NotNull ComponentModule components,
                final @NotNull TypeLiteral<?> contract,
                final @NotNull List<ComponentDescriptor> candidates) {
            super(plugin, components, contract, candidates);
        }

        @Override
        public @NotNull Object get() {
            final var enabled = enabled();
            if (enabled.size() == 1) {
                return instance(enabled.getFirst());
            }
            if (enabled.isEmpty()) {
                throw new ProvisionException("Every component that implements " + contract() + " is disabled");
            }
            throw new ProvisionException(enabled.stream()
                    .map(component -> component.type().getName())
                    .collect(Collectors.joining(
                            ", ",
                            "Several components implement " + contract() + ": ",
                            ". Annotate one with @Primary, or inject Set<" + contract() + ">")));
        }
    }

    /** Provides every enabled implementation, in component order. */
    static final class All extends ComponentProviders<Set<Object>> {
        All(
                final @NotNull WinterPlugin plugin,
                final @NotNull ComponentModule components,
                final @NotNull TypeLiteral<?> contract,
                final @NotNull List<ComponentDescriptor> candidates) {
            super(plugin, components, contract, candidates);
        }

        @Override
        public @NotNull Set<Object> get() {
            return enabled().stream()
                    .map(this::instance)
                    .collect(Collectors.collectingAndThen(
                            Collectors.toCollection(LinkedHashSet::new), Collections::unmodifiableSet));
        }
    }
}
