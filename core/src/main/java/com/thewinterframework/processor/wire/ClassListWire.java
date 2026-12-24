package com.thewinterframework.processor.wire;

import java.util.Collection;
import java.util.function.Predicate;
import org.jetbrains.annotations.NotNull;

public interface ClassListWire {
    @NotNull
    Collection<Class<?>> getWiredClasses();

    /**
     * Returns the classes whose {@code @RequiresPlugin} plugins are installed. The others are not even loaded, since
     * they may extend a class of the missing plugin.
     *
     * @param pluginInstalled whether a plugin is installed
     * @return the classes that can be loaded
     */
    default @NotNull Collection<Class<?>> getWiredClasses(final @NotNull Predicate<String> pluginInstalled) {
        return getWiredClasses();
    }
}
