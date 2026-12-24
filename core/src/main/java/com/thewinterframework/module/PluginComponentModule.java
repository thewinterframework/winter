package com.thewinterframework.module;

import com.google.inject.Binder;
import com.thewinterframework.module.annotation.ModuleComponent;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.PluginModule;
import com.thewinterframework.wire.module.AbstractProcessorModule;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/**
 * Module for plugin components.
 *
 * <p>This module scans for classes annotated with {@link ModuleComponent} and binds them to the injector.
 */
public class PluginComponentModule extends AbstractProcessorModule {

    public PluginComponentModule() {
        super(ModuleComponent.class);
    }

    @Override
    public @NotNull List<Class<? extends PluginModule>> depends(final @NotNull WinterPlugin plugin) {
        try {
            initWire(plugin);

            final var depends = new ArrayList<Class<? extends PluginModule>>();
            for (final var clazz : wire.getWiredClasses()) {
                depends.add((Class<? extends PluginModule>) clazz);
            }
            return depends;
        } catch (final Exception e) {
            plugin.getSLF4JLogger().error("Failed to scan for module components", e);
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean onLoad(final @NotNull WinterPlugin plugin) {
        return true;
    }

    @Override
    public boolean onEnable(final @NotNull WinterPlugin plugin) {
        return true;
    }

    @Override
    public boolean onDisable(final @NotNull WinterPlugin plugin) {
        return true;
    }

    @Override
    public void configure(final @NotNull Binder binder) {}
}
