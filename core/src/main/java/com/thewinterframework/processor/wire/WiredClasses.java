package com.thewinterframework.processor.wire;

import com.thewinterframework.plugin.WinterPlugin;
import java.util.Collection;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/** Loads generated class lists on the current server. */
@ApiStatus.Internal
public final class WiredClasses {
    private WiredClasses() {}

    /**
     * Loads the classes that can exist on this server.
     *
     * @param wire the generated list
     * @param plugin the plugin that owns the list
     * @return the classes, without those that require a missing plugin
     * @throws IllegalStateException when a class needs another class that is missing
     */
    public static @NotNull Collection<Class<?>> load(
            final @NotNull ClassListWire wire, final @NotNull WinterPlugin plugin) {
        try {
            return wire.getWiredClasses(name -> isInstalled(plugin, name));
        } catch (final NoClassDefFoundError missing) {
            throw new IllegalStateException(
                    "Class " + missing.getMessage()
                            + " is missing. If another plugin provides it, add @RequiresPlugin to the component that uses it",
                    missing);
        }
    }

    private static boolean isInstalled(final @NotNull WinterPlugin plugin, final @NotNull String name) {
        final var installed = plugin.getPlatformManager().isPluginInstalled(name);
        if (!installed) {
            plugin.getSLF4JLogger().debug("Skipping a class that requires {}, which is not installed", name);
        }
        return installed;
    }
}
