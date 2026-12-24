package com.thewinterframework.paper.listener.handler;

import com.google.auto.service.AutoService;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.handler.ComponentHandler;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

/** Registers every listener declared with the unified component annotation. */
@AutoService(ComponentHandler.class)
public final class ListenerComponentHandler implements ComponentHandler {

    @Override
    public boolean supports(final @NotNull Class<?> componentType) {
        return Listener.class.isAssignableFrom(componentType);
    }

    @Override
    public void onEnable(final @NotNull ComponentContext context) {
        // Outside a server, as in winter-test, there is nothing to register the listener with.
        if (context.plugin() instanceof final JavaPlugin plugin) {
            Bukkit.getPluginManager().registerEvents((Listener) context.instance(), plugin);
        }
    }

    @Override
    public void onDisable(final @NotNull ComponentContext context) {
        if (context.plugin() instanceof JavaPlugin) {
            HandlerList.unregisterAll((Listener) context.instance());
        }
    }
}
