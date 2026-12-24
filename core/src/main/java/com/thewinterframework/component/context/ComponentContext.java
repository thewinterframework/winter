package com.thewinterframework.component.context;

import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import org.jetbrains.annotations.NotNull;

/** Runtime context shared with component extensions. */
public record ComponentContext(
        @NotNull WinterPlugin plugin, @NotNull ComponentDescriptor descriptor) {

    public @NotNull Class<?> componentType() {
        return descriptor.type();
    }

    public @NotNull Object instance() {
        if (plugin.getInjector() == null) {
            throw new IllegalStateException("Component instances are unavailable before injector creation");
        }
        return plugin.getInjector().getInstance(componentType());
    }
}
