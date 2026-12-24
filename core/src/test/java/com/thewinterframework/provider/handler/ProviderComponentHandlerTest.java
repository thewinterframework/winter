package com.thewinterframework.provider.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.inject.CreationException;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Provider;
import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.component.meta.ComponentDescriptor;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class ProviderComponentHandlerTest {

    @Test
    void resolvesProviderWhenAnotherInterfaceComesFirst() {
        assertEquals("provided", injector(MultiInterfaceProvider.class).getInstance(String.class));
    }

    @Test
    void resolvesProviderThroughGenericSuperclass() {
        assertEquals("provided", injector(InheritedProvider.class).getInstance(String.class));
    }

    @Test
    void rejectsAProviderWithoutAConcreteType() {
        final var failure = assertThrows(CreationException.class, () -> injector(BaseProvider.class));

        assertEquals(
                BaseProvider.class.getName() + " must declare the type that it provides",
                failure.getCause().getMessage());
    }

    private static @NotNull Injector injector(final @NotNull Class<?> provider) {
        return Guice.createInjector(binder ->
                new ProviderComponentHandler().configure(binder, List.of(ComponentDescriptor.from(provider))));
    }

    private interface Marker {}

    @Component
    public static final class MultiInterfaceProvider implements Marker, Provider<String> {
        @Override
        public @NotNull String get() {
            return "provided";
        }
    }

    @Component
    public abstract static class BaseProvider<T> implements Provider<T> {}

    @Component
    public static final class InheritedProvider extends BaseProvider<String> {
        @Override
        public @NotNull String get() {
            return "provided";
        }
    }
}
