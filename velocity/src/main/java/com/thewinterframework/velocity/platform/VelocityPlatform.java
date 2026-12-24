package com.thewinterframework.velocity.platform;

import com.thewinterframework.plugin.platform.PlatformPluginManager;
import com.velocitypowered.api.proxy.ProxyServer;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;

/** Resolves loaded Velocity plugins by their plugin ID. */
public final class VelocityPlatform implements PlatformPluginManager {

    private final @NotNull ProxyServer server;

    /**
     * Creates a plugin lookup backed by the given proxy.
     *
     * @param server the proxy server
     */
    public VelocityPlatform(final @NotNull ProxyServer server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    @Override
    public boolean isPluginInstalled(final @NotNull String pluginId) {
        return server.getPluginManager().getPlugin(pluginId).isPresent();
    }

    /** Velocity has no enabled state, so an installed plugin counts as enabled. */
    @Override
    public boolean isPluginEnabled(final @NotNull String pluginId) {
        return isPluginInstalled(pluginId);
    }
}
