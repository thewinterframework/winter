package com.thewinterframework.service.decorator.lifecycle;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.service.annotation.lifecycle.OnDisable;
import org.jetbrains.annotations.NotNull;

public class OnDisableDecoratorHandler extends LifeCycleDecoratorHandler<OnDisable> {
    @Override
    public @NotNull Class<OnDisable> getAnnotationType() {
        return OnDisable.class;
    }

    @Override
    public void onPluginDisable(final @NotNull WinterPlugin plugin) {
        IllegalStateException failure = null;
        for (final var method : orderedMethods()) {
            try {
                invoke(method, plugin);
            } catch (final IllegalStateException exception) {
                if (failure == null) {
                    failure = exception;
                } else {
                    failure.addSuppressed(exception);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    @Override
    protected boolean reversed() {
        return true;
    }

    @Override
    protected Class<?> @NotNull [] extractAfterAnnotations(final @NotNull OnDisable annotation) {
        return new Class[0];
    }

    @Override
    protected Class<?> @NotNull [] extractBeforeAnnotations(final @NotNull OnDisable annotation) {
        return annotation.before();
    }
}
