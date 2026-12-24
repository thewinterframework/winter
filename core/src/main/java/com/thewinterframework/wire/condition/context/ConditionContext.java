package com.thewinterframework.wire.condition.context;

import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.Stage;
import org.jetbrains.annotations.NotNull;

public class ConditionContext {

  private final WinterPlugin plugin;
  private final Class<?> component;
  private final Stage stage;

  public ConditionContext(final WinterPlugin plugin, final Class<?> component, final @NotNull Stage stage) {
    this.plugin = plugin;
    this.component = component;
    this.stage = stage;
  }

  public WinterPlugin getPlugin() {
    return plugin;
  }

  public Class<?> getComponent() {
    return component;
  }

  /** Returns the stage being evaluated. */
  public @NotNull Stage getStage() {
    return stage;
  }
}
