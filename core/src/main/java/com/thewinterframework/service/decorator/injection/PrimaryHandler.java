package com.thewinterframework.service.decorator.injection;

import com.google.inject.Binder;
import com.thewinterframework.component.decorator.ComponentDecoratorHandler;
import com.thewinterframework.service.annotation.injection.Primary;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.NotNull;

@SuppressWarnings({"unchecked", "rawtypes"})
public class PrimaryHandler implements ComponentDecoratorHandler<Primary> {

    private final @NotNull Map<Class<?>, Class<?>> bindAsMap = new HashMap<>();

    @Override
    public @NotNull Class<Primary> getAnnotationType() {
        return Primary.class;
    }

    @Override
    public void onDiscoverOnType(final @NotNull Class<?> service, final @NotNull Primary annotation) {
        final var superType = annotation.value();
        if (superType != Void.class) {
            bind(superType, service);
            return;
        }

        final var interfaces = service.getInterfaces();
        if (interfaces.length == 0) {
            throw new RuntimeException(
                    "Service " + service.getName() + " has no interfaces! and is annotated with @Primary");
        }

        final var firstInterface = interfaces[0];
        bind(firstInterface, service);
    }

    private void bind(final @NotNull Class<?> contract, final @NotNull Class<?> implementation) {
        final var previous = bindAsMap.putIfAbsent(contract, implementation);
        if (previous != null && previous != implementation) {
            throw new IllegalStateException("Both " + previous.getName() + " and " + implementation.getName()
                    + " are @Primary for " + contract.getName());
        }
    }

    @Override
    public void onConfigure(final @NotNull Binder binder) {
        for (final var entry : bindAsMap.entrySet()) {
            final var superType = (Class) entry.getKey();
            final var impl = (Class) entry.getValue();

            // The implementation is already a singleton; an unscoped link also matches the one @External generates.
            binder.bind(superType).to(impl);
        }
    }
}
