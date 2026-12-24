package com.thewinterframework.processor.wire;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.processor.clazz.ClassWireProcessor;
import java.lang.annotation.Annotation;
import java.util.Collection;
import org.jetbrains.annotations.NotNull;

/** Loads generated class lists on the current server. */
public final class WiredClasses {
    private WiredClasses() {}

    /**
     * Opens the generated list of an annotation and loads its classes.
     *
     * @param plugin the plugin that owns the list
     * @param annotation the annotation that the listed classes have
     * @return the classes, without those that require a missing plugin
     * @throws ReflectiveOperationException when the list was not generated
     * @throws IllegalStateException when a class needs another class that is missing
     */
    public static @NotNull Collection<Class<?>> load(
            final @NotNull WinterPlugin plugin, final @NotNull Class<? extends Annotation> annotation)
            throws ReflectiveOperationException {
        return load(open(plugin, ClassWireProcessor.canonicalWiredClassName(plugin, annotation)), plugin);
    }

    /**
     * Opens a generated list without loading its classes.
     *
     * @param plugin the plugin that owns the list
     * @param className the canonical name of the generated list
     * @return the list
     * @throws ReflectiveOperationException when the list was not generated
     */
    public static @NotNull ClassListWire open(final @NotNull WinterPlugin plugin, final @NotNull String className)
            throws ReflectiveOperationException {
        return Class.forName(className, true, plugin.getClass().getClassLoader())
                .asSubclass(ClassListWire.class)
                .getDeclaredConstructor()
                .newInstance();
    }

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
