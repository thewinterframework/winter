package com.thewinterframework.component;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.Stage;
import com.google.inject.spi.Elements;
import com.thewinterframework.plugin.WinterPlugin;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Creates the injector of a plugin. Platform plugins use it instead of {@link Guice}. */
public final class ComponentInjector {
    private ComponentInjector() {}

    /**
     * Creates an injector that also links interfaces to the components that implement them. A binding declared by any
     * module always wins over an automatic one.
     *
     * @param plugin the plugin, with its modules loaded
     * @param stage the Guice stage
     * @param modules the modules of the plugin
     * @return the injector
     */
    public static @NotNull Injector create(
            final @NotNull WinterPlugin plugin,
            final @NotNull Stage stage,
            final @NotNull Iterable<? extends Module> modules) {
        final var components = plugin.getModuleManager().getModule(ComponentModule.class);
        if (components == null) {
            return Guice.createInjector(stage, modules);
        }
        // Reads the declared bindings once and replays them, so that no module is configured twice.
        final var declared = Elements.getElements(stage, modules);
        return Guice.createInjector(
                stage, List.of(Elements.getModule(declared), new InterfaceBindings(plugin, components, declared)));
    }
}
