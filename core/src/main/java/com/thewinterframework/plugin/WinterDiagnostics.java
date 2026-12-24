package com.thewinterframework.plugin;

import org.jetbrains.annotations.NotNull;

/** Routine framework messages enabled by a compile-time Winter property. */
public final class WinterDiagnostics {

    private static final @NotNull ClassValue<Boolean> DEBUG = new ClassValue<>() {
        @Override
        protected @NotNull Boolean computeValue(final @NotNull Class<?> pluginType) {
            final var resource = "META-INF/winter/debug/" + pluginType.getName();
            return pluginType.getClassLoader().getResource(resource) != null;
        }
    };

    private WinterDiagnostics() {}

    public static void log(
            final @NotNull WinterPlugin plugin, final @NotNull String message, final Object @NotNull ... arguments) {
        if (DEBUG.get(plugin.getBootClass())) {
            plugin.getSLF4JLogger().info(message, arguments);
        } else {
            plugin.getSLF4JLogger().debug(message, arguments);
        }
    }
}
