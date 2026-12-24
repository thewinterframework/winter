package com.thewinterframework.processor.wire;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.processor.clazz.ClassWireProcessor;
import java.lang.annotation.Annotation;
import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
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
        return load(open(plugin, annotation), plugin);
    }

    /**
     * Opens the generated list of an annotation without loading its classes.
     *
     * @param plugin the plugin that owns the list
     * @param annotation the annotation that the listed classes have
     * @return the list
     * @throws ReflectiveOperationException when the list was not generated
     */
    public static @NotNull ClassListWire open(
            final @NotNull WinterPlugin plugin, final @NotNull Class<? extends Annotation> annotation)
            throws ReflectiveOperationException {
        return open(plugin, ClassWireProcessor.canonicalWiredClassName(plugin, annotation));
    }

    /**
     * Finds the classes that {@link #load(ClassListWire, WinterPlugin)} leaves out.
     *
     * @param wire the generated list
     * @param plugin the plugin that owns the list
     * @return the plugin that each class name requires and is not installed, sorted by class name
     */
    public static @NotNull Map<@NotNull String, @NotNull String> missingPlugins(
            final @NotNull ClassListWire wire, final @NotNull WinterPlugin plugin) {
        final var missing = new TreeMap<>(wire.getRequiredPlugins());
        missing.values().removeIf(name -> plugin.getPlatformManager().isPluginInstalled(name));
        return missing;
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
        return Class.forName(className, true, plugin.getBootClass().getClassLoader())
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
            return wire.getWiredClasses(name -> plugin.getPlatformManager().isPluginInstalled(name));
        } catch (final NoClassDefFoundError missing) {
            throw new IllegalStateException(
                    "Class " + missing.getMessage()
                            + " is missing. If another plugin provides it, add @RequiresPlugin to the component that uses it",
                    missing);
        }
    }
}
