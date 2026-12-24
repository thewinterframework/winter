package com.thewinterframework.plugin.platform;

import org.jetbrains.annotations.NotNull;

/** Looks up other plugins on the current platform. */
public interface PlatformPluginManager {

    /**
     * Checks whether a plugin was found by the server, even if it has not been enabled yet. Unlike
     * {@link #isPluginEnabled(String)}, this is reliable while plugins are still loading.
     *
     * @param pluginName the plugin name or ID
     * @return whether the plugin is installed
     */
    boolean isPluginInstalled(final @NotNull String pluginName);

    /**
     * Checks whether a plugin is running.
     *
     * @param pluginName the plugin name or ID
     * @return whether the plugin is enabled
     */
    boolean isPluginEnabled(final @NotNull String pluginName);
}
