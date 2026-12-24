package com.thewinterframework.test.shop;

import com.thewinterframework.module.annotation.ModuleComponent;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.PluginModule;
import org.jetbrains.annotations.NotNull;

/** Needs the real server, as command modules do. */
@ModuleComponent
public final class ServerModule implements PluginModule {
    @Override
    public boolean onEnable(final @NotNull WinterPlugin plugin) {
        throw new IllegalStateException("No server");
    }
}
