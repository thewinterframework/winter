package com.thewinterframework.test;

import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.Stage;
import com.google.inject.util.Modules;
import com.thewinterframework.component.ComponentInjector;
import com.thewinterframework.component.ComponentManager;
import com.thewinterframework.component.admission.SkippedComponent;
import com.thewinterframework.plugin.WinterBootPlugin;
import com.thewinterframework.plugin.lifecycle.PluginLifecycle;
import com.thewinterframework.plugin.lifecycle.PluginPhase;
import com.thewinterframework.plugin.module.PluginModule;
import com.thewinterframework.service.ReloadServiceManager;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

/**
 * A plugin that runs without a server, with its real modules, components, conditions and lifecycle.
 *
 * <p>The boot class is only used to find the generated classes. It is not created, so its own hooks and bindings do not
 * run. Close the test to disable the plugin.
 */
public final class WinterTest implements AutoCloseable {
    private final @NotNull TestPlugin plugin;
    private final @NotNull PluginLifecycle lifecycle;
    private final @Nullable Path temporaryFolder;
    private boolean closed;

    private WinterTest(final @NotNull TestPlugin plugin, final @Nullable Path temporaryFolder) {
        this.plugin = plugin;
        this.lifecycle = new PluginLifecycle(plugin);
        this.temporaryFolder = temporaryFolder;
    }

    /**
     * Prepares a plugin.
     *
     * @param bootClass the class annotated with {@link WinterBootPlugin}
     * @return the builder
     */
    public static @NotNull Builder of(final @NotNull Class<?> bootClass) {
        return new Builder(bootClass);
    }

    /**
     * Returns an instance from the plugin injector.
     *
     * @param type the class or interface
     * @param <T> the type
     * @return the instance
     */
    public <T> @NotNull T get(final @NotNull Class<T> type) {
        return injector().getInstance(type);
    }

    /**
     * Returns the plugin injector.
     *
     * @return the injector
     */
    public @NotNull Injector injector() {
        return Objects.requireNonNull(plugin.getInjector());
    }

    /**
     * Returns the scheduler, whose time only moves when the test says so.
     *
     * @return the scheduler
     */
    public @NotNull TestScheduler scheduler() {
        return plugin.getScheduler();
    }

    /**
     * Returns the data folder of the plugin.
     *
     * @return the folder
     */
    public @NotNull Path dataFolder() {
        return plugin.dataFolder();
    }

    /**
     * Returns the components that do not run, and why.
     *
     * @return the skipped components
     */
    @Unmodifiable
    public @NotNull List<@NotNull SkippedComponent> skipped() {
        return get(ComponentManager.class).skipped();
    }

    /**
     * Reloads the plugin.
     *
     * @throws IllegalStateException when the reload fails
     */
    public void reload() {
        final var result = get(ReloadServiceManager.class).reload();
        if (!result.result()) {
            throw new IllegalStateException("The plugin did not reload", result.throwable());
        }
    }

    /**
     * Disables the plugin. Closing it again does nothing.
     *
     * @throws IllegalStateException when a module or component fails to disable
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            run(PluginPhase.DISABLE, plugin.getModuleManager()::disableModules);
        } finally {
            plugin.getScheduler().cancelAllTasks();
            deleteTemporaryFolder();
        }
    }

    private void start(final @NotNull List<Module> overrides) {
        try {
            run(PluginPhase.SCAN, plugin.getModuleManager()::scanModules);
            run(PluginPhase.LOAD, plugin.getModuleManager()::loadModules);
            run(PluginPhase.INJECTION, () -> {
                final var modules = Modules.override(plugin.modules()).with(overrides);
                plugin.setInjector(ComponentInjector.create(plugin, Stage.PRODUCTION, List.of(modules)));
                return plugin.getModuleManager().injectModules();
            });
            run(PluginPhase.ENABLE, plugin.getModuleManager()::enableModules);
        } catch (final RuntimeException failure) {
            try {
                close();
            } catch (final RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    private void run(final @NotNull PluginPhase phase, final @NotNull Step step) {
        plugin.logger().forgetFailure();
        try {
            lifecycle.run(phase, () -> {
                if (!step.run()) {
                    throw new IllegalStateException(phase + " returned false; the log says why");
                }
            });
        } catch (final Exception exception) {
            final var logged = plugin.logger().failure();
            throw new IllegalStateException("The plugin failed at " + phase, logged == null ? exception : logged);
        }
    }

    private void deleteTemporaryFolder() {
        if (temporaryFolder == null) {
            return;
        }
        try (final var files = Files.walk(temporaryFolder)) {
            for (final var file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @FunctionalInterface
    private interface Step {
        boolean run() throws Exception;
    }

    /** Describes the server and the parts to replace before the plugin starts. */
    public static final class Builder {
        private final @NotNull Class<?> bootClass;
        private final @NotNull Set<String> installed = new HashSet<>();
        private final @NotNull Set<Class<?>> excluded = new HashSet<>();
        private final @NotNull List<Module> overrides = new ArrayList<>();
        private @Nullable Path dataFolder;

        private Builder(final @NotNull Class<?> bootClass) {
            this.bootClass = bootClass;
        }

        /**
         * Adds plugins that are installed and running, for {@code @RequiresPlugin}.
         *
         * @param plugins the plugin names
         * @return this builder
         */
        public @NotNull Builder installed(final @NotNull String @NotNull ... plugins) {
            Collections.addAll(installed, plugins);
            return this;
        }

        /**
         * Skips components or modules, such as those that need a real server.
         *
         * @param types the component and {@link PluginModule} classes
         * @return this builder
         */
        public @NotNull Builder without(final @NotNull Class<?> @NotNull ... types) {
            Collections.addAll(excluded, types);
            return this;
        }

        /**
         * Replaces a binding with an instance, such as a fake or a mock.
         *
         * @param type the bound type
         * @param instance the replacement
         * @param <T> the type
         * @return this builder
         */
        public <T> @NotNull Builder bind(final @NotNull Class<T> type, final @NotNull T instance) {
            return override(binder -> binder.bind(type).toInstance(instance));
        }

        /**
         * Adds bindings that replace those of the plugin.
         *
         * @param module the module with the replacements
         * @return this builder
         */
        public @NotNull Builder override(final @NotNull Module module) {
            overrides.add(module);
            return this;
        }

        /**
         * Uses a data folder of the test. By default, the plugin has an empty one that is deleted at the end.
         *
         * @param folder the data folder
         * @return this builder
         */
        public @NotNull Builder dataFolder(final @NotNull Path folder) {
            this.dataFolder = folder;
            return this;
        }

        /**
         * Loads and enables the plugin.
         *
         * @return the running plugin
         * @throws IllegalStateException when the plugin does not start; the cause is the original failure
         */
        public @NotNull WinterTest start() {
            final var temporaryFolder = dataFolder == null ? createFolder() : null;
            final var folder = dataFolder == null ? temporaryFolder : dataFolder;
            final var test = new WinterTest(new TestPlugin(bootClass, folder, installed, excluded), temporaryFolder);
            test.start(overrides);
            return test;
        }

        private static @NotNull Path createFolder() {
            try {
                return Files.createTempDirectory("winter-test");
            } catch (final IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }
    }
}
