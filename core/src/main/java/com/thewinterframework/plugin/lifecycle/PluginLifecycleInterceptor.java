package com.thewinterframework.plugin.lifecycle;

import com.thewinterframework.plugin.WinterPlugin;
import org.jetbrains.annotations.NotNull;

/** Global plugin lifecycle observer registered through {@link java.util.ServiceLoader}. */
public interface PluginLifecycleInterceptor {

    default int order() {
        return 0;
    }

    default void before(@NotNull PluginPhase phase, @NotNull WinterPlugin plugin) throws Exception {}

    default void after(@NotNull PluginPhase phase, @NotNull WinterPlugin plugin) throws Exception {}

    default void onFailure(@NotNull PluginPhase phase, @NotNull WinterPlugin plugin, @NotNull Throwable failure) {}
}
