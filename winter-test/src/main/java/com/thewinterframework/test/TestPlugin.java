package com.thewinterframework.test;

import com.google.inject.Injector;
import com.google.inject.Module;
import com.thewinterframework.expression.ExpressionResolver;
import com.thewinterframework.expression.JexlExpressionResolver;
import com.thewinterframework.plugin.DataFolder;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.plugin.module.PluginModule;
import com.thewinterframework.plugin.module.PluginModuleManager;
import com.thewinterframework.plugin.platform.PlatformPluginManager;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** Stands in for the boot class, which needs a server. */
final class TestPlugin implements WinterPlugin {
    private final @NotNull Class<?> bootClass;
    private final @NotNull Path dataFolder;
    private final @NotNull Set<Class<?>> excluded;
    private final @NotNull PlatformPluginManager plugins;
    private final @NotNull FailureLogger logger;
    private final @NotNull TestScheduler scheduler = new TestScheduler();
    private final @NotNull PluginModuleManager moduleManager;
    private @NotNull ExpressionResolver expressionResolver = new JexlExpressionResolver();
    private @Nullable Injector injector;

    TestPlugin(
            final @NotNull Class<?> bootClass,
            final @NotNull Path dataFolder,
            final @NotNull Set<String> installed,
            final @NotNull Set<Class<?>> excluded) {
        this.bootClass = bootClass;
        this.dataFolder = dataFolder;
        this.excluded = Set.copyOf(excluded);
        this.plugins = new InstalledPlugins(Set.copyOf(installed));
        this.logger = new FailureLogger(bootClass);
        this.moduleManager = new PluginModuleManager(this);
        for (final var type : excluded) {
            if (PluginModule.class.isAssignableFrom(type)) {
                moduleManager.excludeModule(type.asSubclass(PluginModule.class));
            }
        }
    }

    boolean excludes(final @NotNull Class<?> component) {
        return excluded.contains(component);
    }

    @NotNull
    Path dataFolder() {
        return dataFolder;
    }

    @NotNull
    FailureLogger logger() {
        return logger;
    }

    void setInjector(final @NotNull Injector injector) {
        this.injector = injector;
    }

    @NotNull
    List<Module> modules() {
        final var modules = new ArrayList<Module>();
        modules.add(binder -> {
            binder.bind(WinterPlugin.class).toInstance(this);
            binder.bind(Logger.class).toInstance(getSLF4JLogger());
            binder.bind(Path.class).annotatedWith(DataFolder.class).toInstance(dataFolder);
        });
        modules.addAll(moduleManager.asGuiceModules());
        return modules;
    }

    @Override
    public @NotNull Class<?> getBootClass() {
        return bootClass;
    }

    @Override
    public @Nullable Injector getInjector() {
        return injector;
    }

    @Override
    public @NotNull Logger getSLF4JLogger() {
        return logger.asLogger();
    }

    @Override
    public @NotNull PluginModuleManager getModuleManager() {
        return moduleManager;
    }

    @Override
    public @NotNull ExpressionResolver getExpressionResolver() {
        return expressionResolver;
    }

    @Override
    public void setExpressionResolver(final @NotNull ExpressionResolver resolver) {
        this.expressionResolver = resolver;
    }

    @Override
    public @NotNull TestScheduler getScheduler() {
        return scheduler;
    }

    @Override
    public @NotNull PlatformPluginManager getPlatformManager() {
        return plugins;
    }

    @Override
    public @NotNull String namespace() {
        return bootClass.getSimpleName().toLowerCase(Locale.ROOT);
    }

    private record InstalledPlugins(@NotNull Set<String> names) implements PlatformPluginManager {
        @Override
        public boolean isPluginInstalled(final @NotNull String pluginName) {
            return names.contains(pluginName);
        }

        @Override
        public boolean isPluginEnabled(final @NotNull String pluginName) {
            return names.contains(pluginName);
        }
    }
}
