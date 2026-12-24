package com.thewinterframework.wire.condition.context;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.Stage;
import org.jetbrains.annotations.NotNull;

public class ConditionContext {

    private final @NotNull WinterPlugin plugin;
    private final @NotNull Class<?> component;
    private final @NotNull Stage stage;

    public ConditionContext(
            final @NotNull WinterPlugin plugin, final @NotNull Class<?> component, final @NotNull Stage stage) {
        this.plugin = plugin;
        this.component = component;
        this.stage = stage;
    }

    public @NotNull WinterPlugin getPlugin() {
        return plugin;
    }

    public @NotNull Class<?> getComponent() {
        return component;
    }

    /** Returns the stage being evaluated. */
    public @NotNull Stage getStage() {
        return stage;
    }
}
