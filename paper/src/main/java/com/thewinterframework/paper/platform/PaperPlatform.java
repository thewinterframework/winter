package com.thewinterframework.paper.platform;

import com.thewinterframework.plugin.platform.PlatformPluginManager;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

public class PaperPlatform implements PlatformPluginManager {
    @Override
    public boolean isPluginInstalled(final @NotNull String pluginName) {
        return Bukkit.getPluginManager().getPlugin(pluginName) != null;
    }

    @Override
    public boolean isPluginEnabled(final @NotNull String pluginName) {
        return Bukkit.getPluginManager().isPluginEnabled(pluginName);
    }
}
