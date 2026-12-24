package com.thewinterframework.service;

import com.google.inject.Inject;
import com.thewinterframework.component.ComponentManager;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.service.decorator.lifecycle.LifeCycleDecoratorHandler.LifeCycleResult;
import com.thewinterframework.service.decorator.lifecycle.OnReloadDecoratorHandler;

import java.util.Objects;

/**
 * Manages the reloading of services.
 */
public class ReloadServiceManager {

  private final ComponentManager componentManager;
  private final WinterPlugin plugin;

  @Inject
  public ReloadServiceManager(final ComponentManager componentManager, final WinterPlugin plugin) {
    this.componentManager = componentManager;
    this.plugin = plugin;
  }

  /**
   * Adds a service to be reloaded.
   *
   * @param service       The service
   * @param reloadService The reload service
   */
  public void addOnReload(final Class<?> service, final Runnable reloadService) {
    handler().addReloadMethod(service, reloadService);
  }

  /**
   * Reloads all services and stops at the first failure.
   *
   * @return The result of the reload, with the failure if there was one
   */
  public LifeCycleResult reload() {
    return handler().execute(plugin);
  }

  private OnReloadDecoratorHandler handler() {
    return Objects.requireNonNull(componentManager.getDecorator(OnReloadDecoratorHandler.class));
  }
}
