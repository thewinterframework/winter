package com.thewinterframework.provider.handler;

import com.google.auto.service.AutoService;
import com.google.inject.Binder;
import com.google.inject.Provider;
import com.google.inject.TypeLiteral;
import com.thewinterframework.component.handler.ComponentHandler;
import com.thewinterframework.component.meta.ComponentDescriptor;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.Collection;
import org.jetbrains.annotations.NotNull;

/** Adds Guice provider bindings for provider components. */
@AutoService(ComponentHandler.class)
public final class ProviderComponentHandler implements ComponentHandler {

    @Override
    public boolean supports(final @NotNull Class<?> componentType) {
        return Provider.class.isAssignableFrom(componentType);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void configure(final @NotNull Binder binder, final @NotNull Collection<ComponentDescriptor> components) {
        for (final var component : components) {
            final var providerType = (Class<? extends Provider<?>>) component.type();
            final var providedType = resolveProvidedType(providerType);
            binder.bind((TypeLiteral) TypeLiteral.get(providedType)).toProvider((Class) providerType);
        }
    }

    private @NotNull Type resolveProvidedType(final @NotNull Class<? extends Provider<?>> providerType) {
        final var provider =
                TypeLiteral.get(providerType).getSupertype(Provider.class).getType();
        if (provider instanceof final ParameterizedType parameterized
                && !(parameterized.getActualTypeArguments()[0] instanceof TypeVariable<?>)) {
            return parameterized.getActualTypeArguments()[0];
        }
        throw new IllegalStateException(providerType.getName() + " must declare the type that it provides");
    }
}
