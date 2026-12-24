package com.thewinterframework.service.decorator.lifecycle;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.service.annotation.lifecycle.OnEnable;
import org.jetbrains.annotations.NotNull;

public class OnEnableDecoratorHandler extends LifeCycleDecoratorHandler<OnEnable> {
    @Override
    public @NotNull Class<OnEnable> getAnnotationType() {
        return OnEnable.class;
    }

    @Override
    public void onPluginEnable(final @NotNull WinterPlugin plugin) {
        orderedMethods().forEach(method -> invoke(method, plugin));
    }

    @Override
    protected Class<?> @NotNull [] extractAfterAnnotations(final @NotNull OnEnable annotation) {
        return annotation.after();
    }

    @Override
    protected Class<?> @NotNull [] extractBeforeAnnotations(final @NotNull OnEnable annotation) {
        return new Class[0];
    }
}
