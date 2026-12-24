package com.thewinterframework.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Module;
import com.google.inject.ProvisionException;
import com.thewinterframework.processor.component.ExposedServicesProcessor;
import com.thewinterframework.processor.wire.ClassListWire;
import com.thewinterframework.service.processor.ExposeAnnotationProcessorAPI;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.ToolProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExposedServicesProcessingTest {

    private static final @NotNull String MODULE = "ExposedServicesModule";
    private static final @NotNull String CONTRACT = """
      package economy.api;
      import com.thewinterframework.service.annotation.expose.Expose;
      @Expose public interface EconomyService {}
      """;
    private static final @NotNull String IMPLEMENTATION = """
      package economy;
      import com.thewinterframework.component.annotation.External;
      import economy.api.EconomyService;
      @External public final class DefaultEconomyService implements EconomyService {}
      """;

    @TempDir
    @NotNull
    Path directory;

    @Test
    void consumersReceiveTheInstanceOwnedByTheProvider() throws Exception {
        final var api = compileApi();
        final var provider = compile(
                "provider",
                List.of(api),
                plugin("economy", "EconomyPlugin"),
                IMPLEMENTATION
                        .replace("@External", "")
                        .replace("import com.thewinterframework.component.annotation.External;", ""));
        final var shop = compile("shop", List.of(api), plugin("shop", "ShopPlugin"));
        final var auction = compile("auction", List.of(api), plugin("auction", "AuctionPlugin"));

        assertNull(moduleName(provider, "economy", api));
        try (final var loader = loader(api, provider, shop, auction)) {
            final var contract = loader.loadClass("economy.api.EconomyService");
            final var implementation = loader.loadClass("economy.DefaultEconomyService");
            final var shopInjector = consumer(loader, "shop");

            final var missing = assertThrows(ProvisionException.class, () -> shopInjector.getInstance(contract));
            assertTrue(missing.getMessage().contains("EconomyPluginAPI is not available"));

            final var owned = install(loader, contract, implementation);
            assertSame(owned, shopInjector.getInstance(contract));
            assertSame(owned, consumer(loader, "auction").getInstance(contract));
        }
    }

    @Test
    void anAbsentPluginDoesNotBreakItsConsumer() throws Exception {
        final var api = compileApi();
        final var shop = compile("shop", List.of(api), plugin("shop", "ShopPlugin"));

        try (final var loader = loader(shop)) {
            assertNotNull(consumer(loader, "shop"));
        }
    }

    @Test
    void anExternalImplementationKeepsItsOwnCopyPerConsumer() throws Exception {
        final var api = compileApi();
        final var library = compile("library", List.of(api), IMPLEMENTATION);
        final var shop = compile("shop", List.of(api, library), plugin("shop", "ShopPlugin"));

        assertNull(moduleName(shop, "shop", api, library));
    }

    @Test
    void apisOutsideTheCompileClasspathAreSkipped() throws Exception {
        final var api = compileApi();
        final var shop = compile("shop", List.of(api), List.of(), plugin("shop", "ShopPlugin"));

        assertNull(moduleName(shop, "shop"));
    }

    private @NotNull Path compileApi() throws Exception {
        final var root = directory.resolve("api");
        final var properties = root.resolve("src/main/resources/winter.properties");
        Files.createDirectories(properties.getParent());
        Files.writeString(properties, """
        winter.project.type=API
        winter.plugin.package=economy
        winter.plugin.name=EconomyPlugin
        """);
        final var output = compile("api", List.of(), CONTRACT);
        assertEquals(
                "economy.api.EconomyService=economy.EconomyPluginAPI\n",
                Files.readString(output.resolve(ExposedServicesProcessor.INDEX)));
        return output;
    }

    private static @NotNull String plugin(final @NotNull String packageName, final @NotNull String name) {
        return """
        package %s;
        @com.thewinterframework.plugin.WinterBootPlugin public final class %s {}
        """.formatted(packageName, name);
    }

    /** Publishes the provider API the way the generated ExposeAPIModule does when the plugin is enabled. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static @NotNull Object install(
            final @NotNull ClassLoader loader, final @NotNull Class<?> contract, final @NotNull Class<?> implementation)
            throws Exception {
        final var injector = Guice.createInjector(binder ->
                binder.bind((Class) contract).to((Class) implementation).in(com.google.inject.Scopes.SINGLETON));
        final var apiType = loader.loadClass("economy.EconomyPluginAPI");
        final var api = injector.getInstance(loader.loadClass("economy.DefaultEconomyPluginAPI"));
        loader.loadClass("economy.EconomyPluginAPI$Provider")
                .getMethod("setInstance", apiType)
                .invoke(null, api);
        return injector.getInstance(contract);
    }

    private static @NotNull Injector consumer(final @NotNull ClassLoader loader, final @NotNull String packageName)
            throws Exception {
        final var type = loader.loadClass(packageName + ".autogenerated_winter_modules." + MODULE);
        return Guice.createInjector((Module) type.getDeclaredConstructor().newInstance());
    }

    private @Nullable String moduleName(
            final @NotNull Path output, final @NotNull String packageName, final Path @NotNull ... dependencies)
            throws Exception {
        final var paths = new ArrayList<>(List.of(dependencies));
        paths.add(output);
        try (final var loader = loader(paths.toArray(Path[]::new))) {
            final var wire = (ClassListWire)
                    loader.loadClass(packageName + ".autogenerated_winter_modules.ProcessorModuleProvider")
                            .getDeclaredConstructor()
                            .newInstance();
            return wire.getWiredClasses().stream()
                    .map(Class::getSimpleName)
                    .filter(MODULE::equals)
                    .findFirst()
                    .orElse(null);
        }
    }

    private @NotNull URLClassLoader loader(final Path @NotNull ... outputs) throws Exception {
        final var urls = new URL[outputs.length];
        for (var index = 0; index < outputs.length; index++) {
            urls[index] = outputs[index].toUri().toURL();
        }
        return new URLClassLoader(urls, getClass().getClassLoader());
    }

    private @NotNull Path compile(
            final @NotNull String module, final @NotNull List<Path> dependencies, final String @NotNull ... sources)
            throws Exception {
        return compile(module, dependencies, dependencies, sources);
    }

    private @NotNull Path compile(
            final @NotNull String module,
            final @NotNull List<Path> processorPath,
            final @NotNull List<Path> classPath,
            final String @NotNull ... sources)
            throws Exception {
        final var root = directory.resolve(module);
        final var output = root.resolve("build/classes/java/main");
        Files.createDirectories(output);
        Files.writeString(root.resolve("build.gradle.kts"), "");
        final var files = new ArrayList<Path>();
        for (final var source : sources) {
            final var name = source.replaceAll("(?s).*public (?:final class|interface) (\\w+).*", "$1");
            files.add(Files.writeString(root.resolve(name + ".java"), source, StandardCharsets.UTF_8));
        }
        final var fullClassPath = new StringBuilder(System.getProperty("java.class.path"));
        classPath.forEach(path -> fullClassPath.append(File.pathSeparator).append(path));

        final var originalLoader = Thread.currentThread().getContextClassLoader();
        final var compiler = ToolProvider.getSystemJavaCompiler();
        try (final var processorLoader = loader(processorPath.toArray(Path[]::new));
                final var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            Thread.currentThread().setContextClassLoader(processorLoader);
            final var task = compiler.getTask(
                    null,
                    manager,
                    null,
                    List.of("-classpath", fullClassPath.toString(), "-d", output.toString(), "-parameters"),
                    null,
                    manager.getJavaFileObjectsFromPaths(files));
            task.setProcessors(List.of(new ExposeAnnotationProcessorAPI(), new WinterProcessor()));
            assertEquals(Boolean.TRUE, task.call(), () -> "Compilation failed: " + Arrays.toString(sources));
        } finally {
            Thread.currentThread().setContextClassLoader(originalLoader);
        }
        return output;
    }
}
