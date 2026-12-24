package com.thewinterframework.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.inject.Guice;
import com.google.inject.Provider;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class ProviderModuleTest {

    @Test
    void resolvesProviderWhenAnotherInterfaceComesFirst() {
        final var module = new TestProviderModule();
        module.add(MultiInterfaceProvider.class);

        final var injector = Guice.createInjector(module);

        assertEquals("provided", injector.getInstance(String.class));
    }

    @Test
    void resolvesProviderThroughGenericSuperclass() {
        final var module = new TestProviderModule();
        module.add(InheritedProvider.class);

        assertEquals("provided", Guice.createInjector(module).getInstance(String.class));
    }

    private static final class TestProviderModule extends ProviderModule {
        private void add(final @NotNull Class<?> providerType) {
            activeComponents.add(providerType);
        }
    }

    private interface Marker {}

    public static final class MultiInterfaceProvider implements Marker, Provider<String> {
        @Override
        public @NotNull String get() {
            return "provided";
        }
    }

    public abstract static class BaseProvider<T> implements Provider<T> {}

    public static final class InheritedProvider extends BaseProvider<String> {
        @Override
        public @NotNull String get() {
            return "provided";
        }
    }
}
