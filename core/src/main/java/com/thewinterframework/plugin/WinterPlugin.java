package com.thewinterframework.plugin;

import com.google.inject.Binder;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.thewinterframework.expression.ExpressionResolver;
import com.thewinterframework.plugin.module.PluginModuleManager;
import com.thewinterframework.plugin.platform.PlatformPluginManager;
import com.thewinterframework.scheduler.PluginScheduler;
import java.time.ZoneId;
import net.kyori.adventure.key.Namespaced;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/** This class should be extended by any plugin that is used by the WinterBoot annotation. */
public interface WinterPlugin extends Module, Namespaced {

    /**
     * Returns the {@code @WinterBootPlugin} class, whose package and class loader contain the generated classes. Only a
     * plugin that runs on behalf of another class, such as the one of {@code winter-test}, overrides it.
     *
     * @return the boot class
     */
    default @NotNull Class<?> getBootClass() {
        return getClass();
    }

    @Override
    default void configure(final @NotNull Binder binder) {
        // Override this handle to bind your classes
    }

    /**
     * Called when the plugin is loaded <br>
     * <b>NOTE: Plugin injections is not available at this point</b>
     */
    default void onPluginLoad() {
        // Override this handle to perform actions when the plugin is loaded
    }

    /**
     * Called when the plugin is enabled <br>
     * <b>NOTE: Plugin injections is available at this point</b>
     */
    default void onPluginEnable() {
        // Override this handle to perform actions when the plugin is enabled
    }

    /**
     * Called when the plugin is disabled <br>
     * <b>NOTE: Plugin injections is available at this point</b>
     */
    default void onPluginDisable() {
        // Override this handle to perform actions when the plugin is disabled
    }

    /**
     * Returns the plugin injector. It exists once the modules are loaded, so it is missing during {@code onPluginLoad}
     * and while modules are configured.
     *
     * @return the plugin injector, or null if it has not been created yet
     */
    @Nullable
    Injector getInjector();

    /**
     * Returns the plugin logger
     *
     * @return the plugin logger
     */
    @NotNull
    Logger getSLF4JLogger();

    /**
     * Returns the plugin module manager
     *
     * @return the plugin module manager
     */
    @NotNull
    PluginModuleManager getModuleManager();

    /**
     * Returns the annotation expression resolver
     *
     * @return the annotation expression resolver
     */
    @NotNull
    ExpressionResolver getExpressionResolver();

    /**
     * Sets the annotation expression resolver
     *
     * @param resolver the annotation expression resolver
     */
    void setExpressionResolver(final @NotNull ExpressionResolver resolver);

    /**
     * Returns the plugin zone id
     *
     * @return the plugin zone id
     */
    default @NotNull ZoneId getZoneId() {
        return ZoneId.systemDefault();
    }

    /**
     * Returns the task scheduler
     *
     * @return the task scheduler
     */
    @NotNull
    PluginScheduler getScheduler();

    /**
     * Returns the platform plugin manager
     *
     * @return the platform plugin manager
     */
    @NotNull
    PlatformPluginManager getPlatformManager();
}
