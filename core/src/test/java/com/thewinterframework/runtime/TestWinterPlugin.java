package com.thewinterframework.runtime;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.Stage;
import com.thewinterframework.expression.ExpressionResolver;
import com.thewinterframework.expression.JexlExpressionResolver;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.PluginModuleManager;
import com.thewinterframework.plugin.platform.PlatformPluginManager;
import com.thewinterframework.scheduler.PluginScheduler;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** Runs the same phases as the platform plugins, without a server. */
public abstract class TestWinterPlugin implements WinterPlugin {

  /** What the components under test did, in order. */
  public static final List<String> EVENTS = new CopyOnWriteArrayList<>();

  public final Set<String> installedPlugins = new HashSet<>();
  public final Set<String> enabledPlugins = new HashSet<>();

  private final Logger logger = LoggerFactory.getLogger("winter-test");
  private final PluginModuleManager modules = new PluginModuleManager(this);
  private ExpressionResolver expressions = new JexlExpressionResolver();
  private Injector injector;

  public final boolean load() {
    return modules.scanModules() && modules.loadModules();
  }

  public final boolean enable() {
    final var guiceModules = new ArrayList<Module>();
    guiceModules.add(binder -> binder.bind(WinterPlugin.class).toInstance(this));
    guiceModules.addAll(modules.asGuiceModules());
    injector = Guice.createInjector(Stage.PRODUCTION, guiceModules);
    return modules.injectModules() && modules.enableModules();
  }

  public final boolean disable() {
    return modules.disableModules();
  }

  @Override
  public Injector getInjector() {
    return injector;
  }

  @Override
  public Logger getSLF4JLogger() {
    return logger;
  }

  @Override
  public PluginModuleManager getModuleManager() {
    return modules;
  }

  @Override
  public ExpressionResolver getExpressionResolver() {
    return expressions;
  }

  @Override
  public void setExpressionResolver(final ExpressionResolver resolver) {
    expressions = resolver;
  }

  @Override
  public PluginScheduler getScheduler() {
    return (PluginScheduler) Proxy.newProxyInstance(PluginScheduler.class.getClassLoader(),
        new Class<?>[]{PluginScheduler.class}, (proxy, method, arguments) -> {
          EVENTS.add("scheduled");
          return 1;
        });
  }

  @Override
  public PlatformPluginManager getPlatformManager() {
    return new PlatformPluginManager() {
      @Override
      public boolean isPluginInstalled(final @NotNull String name) {
        return installedPlugins.contains(name);
      }

      @Override
      public boolean isPluginEnabled(final @NotNull String name) {
        return enabledPlugins.contains(name);
      }
    };
  }

  @Override
  public @NotNull String namespace() {
    return "test";
  }
}
