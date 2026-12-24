package com.thewinterframework.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.inject.CreationException;
import com.thewinterframework.processor.WinterProcessor;
import com.thewinterframework.service.ReloadServiceManager;
import com.thewinterframework.service.processor.ExposeAnnotationProcessorAPI;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Compiles small plugins with the real processors and runs them through every phase. */
class PluginRuntimeTest {

    private static final @NotNull String IMPORTS = """
      package test;
      import com.google.inject.*;
      import com.thewinterframework.component.annotation.*;
      import com.thewinterframework.service.annotation.expose.*;
      import com.thewinterframework.service.annotation.injection.*;
      import com.thewinterframework.service.annotation.lifecycle.*;
      import com.thewinterframework.service.annotation.scheduler.*;
      import com.thewinterframework.wire.condition.common.expression.*;
      import com.thewinterframework.wire.condition.common.plugin.*;
      import static com.thewinterframework.runtime.TestWinterPlugin.EVENTS;
      """;

    /** Records its constructor, enable, task, reload and disable. */
    private static final @NotNull String TRACED_BODY = """
      {
        public Traced() { EVENTS.add("constructor"); }
        @OnEnable public void enable() { EVENTS.add("enable"); }
        @RepeatingTask(every = "1", unit = "SECONDS") public void task() { }
        @OnDisable public void disable() { EVENTS.add("disable"); }
      }
      """;

    @TempDir
    @NotNull
    Path directory;

    private final @NotNull List<URLClassLoader> loaders = new ArrayList<>();

    @BeforeEach
    void clearEvents() {
        TestWinterPlugin.EVENTS.clear();
    }

    @AfterEach
    void closeLoaders() throws Exception {
        for (final var loader : loaders) {
            loader.close();
        }
    }

    @Test
    void aFalseEnableConditionKeepsTheComponentInert() throws Exception {
        final var plugin = plugin("@Component @RequiresExpr(\"false\") public class Traced " + TRACED_BODY);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of(), events());
    }

    @Test
    void aTrueEnableConditionRunsTheWholeLifecycle() throws Exception {
        final var plugin = plugin("@Component @RequiresExpr(\"true\") public class Traced " + TRACED_BODY);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(
                List.of("constructor", "disable", "enable", "scheduled"),
                events().stream().sorted().toList());
    }

    @Test
    void stereotypesBehaveLikeComponentsWithARole() throws Exception {
        final var plugin = plugin("public class Token { }", """
        @com.thewinterframework.provider.annotation.ProviderComponent
        public class TokenProvider implements Provider<Token> {
          @Override public Token get() { EVENTS.add("provider"); return new Token(); }
        }
        """, """
        @com.thewinterframework.service.annotation.Service
        public class TokenService {
          @Inject public TokenService(Token token) { }
          @OnEnable public void enable() { EVENTS.add("service"); }
        }
        """, """
        @com.thewinterframework.module.annotation.ModuleComponent
        public class TokenModule implements com.thewinterframework.plugin.module.PluginModule {
          @Override public boolean onLoad(com.thewinterframework.plugin.WinterPlugin plugin) {
            EVENTS.add("module");
            return true;
          }
        }
        """);

        assertTrue(plugin.load() && plugin.enable());
        assertEquals(List.of("module", "provider", "service"), events());
    }

    @Test
    void injectedComponentsStartFirstAndStopLast() throws Exception {
        final var plugin = plugin("""
        public interface Store { }
        """, """
        @Component @Primary(Store.class) public class ZStore implements Store { @OnEnable public void open() { EVENTS.add("store open"); } @OnDisable public void close() { EVENTS.add("store closed"); } }
        """, """
        @Component public class YCache { @Inject public YCache(Store store) { } }
        """, """
        @Component public class ARepository { @Inject public ARepository(YCache cache) { } @OnEnable public void open() { EVENTS.add("repository open"); } @OnDisable public void close() { EVENTS.add("repository closed"); } }
        """);
        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("store open", "repository open", "repository closed", "store closed"), events());
    }

    @Test
    void explicitOrderWinsOverAnInjectedDependency() throws Exception {
        final var plugin = plugin("""
        @Component public class Store { @OnEnable public void open() { EVENTS.add("store open"); } @OnDisable public void close() { EVENTS.add("store closed"); } }
        """, """
        @Component @LoadBefore(Store.class) public class Warmup { @Inject public Warmup(Store store) { } @OnEnable public void open() { EVENTS.add("warmup open"); } @OnDisable public void close() { EVENTS.add("warmup closed"); } }
        """);
        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("warmup open", "store open", "store closed", "warmup closed"), events());
    }

    @Test
    void componentsThatInjectEachOtherStillStart() throws Exception {
        final var plugin = plugin("""
        public interface Left { }
        """, """
        @Component @Primary(Left.class) public class DefaultLeft implements Left { @Inject public DefaultLeft(Right right) { } @OnEnable public void open() { EVENTS.add("left open"); } @OnDisable public void close() { EVENTS.add("left closed"); } }
        """, """
        @Component public class Right { @Inject public Right(Left left) { } @OnEnable public void open() { EVENTS.add("right open"); } @OnDisable public void close() { EVENTS.add("right closed"); } }
        """);
        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(4, events().size());
    }

    @Test
    void aComponentMayExtendAClassOfAMissingPlugin() throws Exception {
        final var plugin = plugin("public abstract class Expansion { }", """
        @Component @RequiresPlugin("PlaceholderAPI") public class Hook extends Expansion { @OnEnable public void open() { EVENTS.add("hook open"); } @OnDisable public void close() { EVENTS.add("hook closed"); } }
        """, """
        @Component public class Other { @OnEnable public void open() { EVENTS.add("other open"); } @OnDisable public void close() { EVENTS.add("other closed"); } }
        """);
        removeCompiledClass("Expansion");

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("other open", "other closed"), events());
    }

    @Test
    void aMissingClassWithoutRequiresPluginStopsTheLoad() throws Exception {
        final var plugin =
                plugin("public abstract class Expansion { }", "@Component public class Hook extends Expansion { }");
        removeCompiledClass("Expansion");

        assertFalse(plugin.load());
    }

    @Test
    void conditionsApplyToModules() throws Exception {
        final var plugin = plugin("""
        @com.thewinterframework.module.annotation.ModuleComponent @RequiresPlugin("Missing")
        public class NeedsPlugin implements com.thewinterframework.plugin.module.PluginModule {
          @Override public boolean onEnable(com.thewinterframework.plugin.WinterPlugin plugin) { EVENTS.add("needs plugin"); return true; }
        }
        """, """
        @com.thewinterframework.module.annotation.ModuleComponent @RequiresExpr("false")
        public class Off implements com.thewinterframework.plugin.module.PluginModule {
          @Override public boolean onEnable(com.thewinterframework.plugin.WinterPlugin plugin) { EVENTS.add("off"); return true; }
        }
        """, """
        @com.thewinterframework.module.annotation.ModuleComponent @RequiresExpr("true") @LoadBefore({NeedsPlugin.class, Off.class})
        public class On implements com.thewinterframework.plugin.module.PluginModule {
          @Override public boolean onEnable(com.thewinterframework.plugin.WinterPlugin plugin) { EVENTS.add("on"); return true; }
        }
        """);
        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("on"), events());
    }

    @Test
    void aModuleCannotDependOnASkippedModule() throws Exception {
        final var plugin = plugin("""
        @com.thewinterframework.module.annotation.ModuleComponent @RequiresPlugin("Missing")
        public class Bridge implements com.thewinterframework.plugin.module.PluginModule {
          @Override public boolean onEnable(com.thewinterframework.plugin.WinterPlugin plugin) { EVENTS.add("bridge"); return true; }
        }
        """, """
        @com.thewinterframework.module.annotation.ModuleComponent
        public class Feature implements com.thewinterframework.plugin.module.PluginModule {
          @Override public java.util.List<Class<? extends com.thewinterframework.plugin.module.PluginModule>> depends(com.thewinterframework.plugin.WinterPlugin plugin) { return java.util.List.of(Bridge.class); }
        }
        """);
        assertFalse(plugin.load());
    }

    @Test
    void componentAnnotationsInAModuleDoNotCompile() {
        final var failure = assertThrows(AssertionError.class, () -> plugin("""
        @com.thewinterframework.module.annotation.ModuleComponent
        public class Broken implements com.thewinterframework.plugin.module.PluginModule {
          @OnEnable public void start() { }
        }
        """));

        assertTrue(failure.getMessage().contains("@OnEnable has no effect in a PluginModule"), failure.getMessage());
    }

    @Test
    void anInterfaceWithOneImplementationNeedsNoBinding() throws Exception {
        final var plugin = plugin("""
        public interface Store<T> { }
        """, """
        public abstract class Base<T> implements Store<T> { }
        """, """
        @Component public class Names extends Base<String> { }
        """, """
        @Component public class Ages extends Base<Integer> { }
        """, """
        @Component public class User { @Inject public User(Store<String> names, Store<Integer> ages) { EVENTS.add(names.getClass().getSimpleName() + ages.getClass().getSimpleName()); } }
        """);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("NamesAges"), events());
    }

    @Test
    void declaredBindingsWinOverAutomaticOnes() throws Exception {
        final var plugin = plugin("""
        public interface Store { }
        """, """
        @Component public class Automatic implements Store { }
        """, """
        public class Declared implements Store { }
        """, """
        @com.thewinterframework.module.annotation.ModuleComponent public class Bindings extends AbstractModule implements com.thewinterframework.plugin.module.PluginModule {
          @Provides Store store() { return new Declared(); }
        }
        """, """
        @Component public class User { @Inject public User(Store store) { EVENTS.add(store.getClass().getSimpleName()); } }
        """);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("Declared"), events());
    }

    @Test
    void primaryChoosesAmongSeveralImplementations() throws Exception {
        final var plugin = plugin("""
        public interface Store { }
        """, """
        @Component public class First implements Store { }
        """, """
        @Component @Primary public class Second implements Store { }
        """, """
        @Component public class User { @Inject public User(Store store, java.util.Set<Store> all) { EVENTS.add(store.getClass().getSimpleName() + all.size()); } }
        """);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("Second2"), events());
    }

    @Test
    void anAmbiguousInterfaceFailsOnlyWhenItIsInjected() throws Exception {
        final var plugin = plugin("""
        public interface Store { }
        """, """
        @Component public class First implements Store { }
        """, """
        @Component public class Second implements Store { }
        """);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());

        final var ambiguous = plugin(
                "public interface Store { }",
                "@Component public class First implements Store { }",
                "@Component public class Second implements Store { }",
                "@Component public class User { @Inject public User(Store store) { } }");
        assertTrue(ambiguous.load());
        final var failure = assertThrows(CreationException.class, ambiguous::enable);
        assertTrue(
                failure.getMessage().contains("test.First, test.Second. Annotate one with @Primary"),
                failure.getMessage());
    }

    @Test
    void aSetHasEveryEnabledImplementationInOrder() throws Exception {
        final var plugin = plugin("""
        public interface Step { }
        """, """
        @Component public class A implements Step { @OnEnable public void open() { EVENTS.add("A open"); } }
        """, """
        @Component @ComponentPriority(-1) public class B implements Step { }
        """, """
        @Component @RequiresExpr("false") public class Off implements Step { }
        """, """
        @Component @RequiresPlugin("Missing") public class Hook implements Step { }
        """, """
        @Component public class AFlow {
          private final java.util.Set<Step> steps;
          @Inject public AFlow(java.util.Set<Step> steps) { this.steps = steps; }
          @OnEnable public void open() { steps.forEach(step -> EVENTS.add(step.getClass().getSimpleName())); }
        }
        """);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("A open", "B", "A"), events());
    }

    @Test
    void aSetWithoutImplementationsIsEmpty() throws Exception {
        final var plugin = plugin("""
        public interface Hook { }
        """, """
        @Component @RequiresPlugin("Missing") public class VaultHook implements Hook { }
        """, """
        public class Hooks { @Inject public Hooks(java.util.Set<Hook> hooks) { EVENTS.add("hooks " + hooks.size()); } }
        """, """
        @Component public class User { @Inject public User(Hooks hooks) { } }
        """);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("hooks 0"), events());
    }

    @Test
    void theImplementationWhosePluginIsRunningIsChosen() throws Exception {
        final var plugin = plugin("""
        public interface Economy { }
        """, """
        @Component @RequiresPlugin("Vault") public class VaultEconomy implements Economy { }
        """, """
        @Component @RequiresExpr("false") public class OtherEconomy implements Economy { }
        """, """
        @Component public class User { @Inject public User(Economy economy) { EVENTS.add(economy.getClass().getSimpleName()); } }
        """);

        plugin.installedPlugins.add("Vault");
        plugin.enabledPlugins.add("Vault");
        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
        assertEquals(List.of("VaultEconomy"), events());
    }

    @Test
    void aModuleCanDependOnComponentsInAPluginWithoutAny() throws Exception {
        final var plugin = plugin("""
        @com.thewinterframework.module.annotation.ModuleComponent
        public class Addon implements com.thewinterframework.plugin.module.PluginModule {
          @Override public java.util.List<Class<? extends com.thewinterframework.plugin.module.PluginModule>> depends(
              com.thewinterframework.plugin.WinterPlugin plugin) {
            return java.util.List.of(com.thewinterframework.component.ComponentModule.class);
          }
        }
        """);

        assertTrue(plugin.load() && plugin.enable() && plugin.disable());
    }

    @Test
    void requiredPluginOnlyHasToBeEnabledWhenThisPluginEnables() throws Exception {
        final var plugin = plugin("@Component @RequiresPlugin(\"Vault\") public class Traced " + TRACED_BODY);
        plugin.installedPlugins.add("Vault");
        assertTrue(plugin.load());

        plugin.enabledPlugins.add("Vault");
        assertTrue(plugin.enable());
        assertTrue(events().contains("enable"));
    }

    @Test
    void aRequiredPluginThatIsMissingOrFailedKeepsTheComponentInert() throws Exception {
        final var source = "@Component @RequiresPlugin(\"Vault\") public class Traced " + TRACED_BODY;
        final var missing = plugin(source);
        assertTrue(missing.load() && missing.enable() && missing.disable());

        final var failed = plugin(source);
        failed.installedPlugins.add("Vault");
        assertTrue(failed.load() && failed.enable() && failed.disable());
        assertEquals(List.of(), events());
    }

    @Test
    void aFailingEnableMethodFailsThePlugin() throws Exception {
        final var plugin = plugin("""
        @Component public class Broken {
          @OnEnable public void enable() { throw new IllegalStateException("boom"); }
        }
        """);

        assertTrue(plugin.load());
        assertFalse(plugin.enable());
    }

    @Test
    void everyDisableMethodRunsWhenOneFails() throws Exception {
        final var plugin = plugin(
                disabling("First", "EVENTS.add(\"first\");"),
                disabling("Middle", "throw new IllegalStateException(\"boom\");"),
                disabling("Last", "EVENTS.add(\"last\");"));

        assertTrue(plugin.load() && plugin.enable());
        assertFalse(plugin.disable());
        assertEquals(List.of("first", "last"), events().stream().sorted().toList());
    }

    @Test
    void lifecycleMethodsFollowComponentOrderAndDisableInReverse() throws Exception {
        final var plugin = plugin(
                ordered("@LoadAfter(Zebra.class)", "Alpha"),
                ordered("", "Zebra"),
                ordered("@ComponentPriority(-10)", "Priority"));

        assertTrue(plugin.load() && plugin.enable());
        assertEquals(List.of("Priority on", "Zebra on", "Alpha on"), events());
        TestWinterPlugin.EVENTS.clear();
        assertTrue(plugin.disable());
        assertEquals(List.of("Alpha off", "Zebra off", "Priority off"), events());
    }

    @Test
    void componentOrderHoldsNextToMethodOrder() throws Exception {
        final var plugin = plugin("""
        @Component @ComponentPriority(-10) public class Alpha {
          @OnEnable(after = Zebra.class) public void on() { EVENTS.add("Alpha on"); }
          @OnDisable public void off() { EVENTS.add("Alpha off"); }
        }
        """, ordered("@LoadAfter(Alpha.class)", "Middle"), ordered("", "Zebra"));

        assertTrue(plugin.load() && plugin.enable());
        assertEquals(List.of("Zebra on", "Alpha on", "Middle on"), events());
    }

    @Test
    void aContradictoryDisableOrderStopsStartup() throws Exception {
        final var plugin = plugin("""
        @Component @LoadBefore(Last.class) public class First {
          @OnEnable public void on() { EVENTS.add("on"); }
          @OnDisable(before = Last.class) public void off() { }
        }
        """, "@Component public class Last { @OnDisable public void off() { } }");

        assertTrue(plugin.load());
        assertFalse(plugin.enable());
        assertEquals(List.of(), events());
    }

    @Test
    void inheritedLifecycleMethodsRunOnceUnlessOverridden() throws Exception {
        final var plugin = plugin("""
        public abstract class Base<T> {
          @OnEnable public void inherited() { EVENTS.add("inherited " + getClass().getSimpleName()); }
          @OnEnable private void hidden() { EVENTS.add("private " + getClass().getSimpleName()); }
          @OnEnable public Object covariant() { EVENTS.add("base"); return null; }
        }
        """, """
        @Component public class Child extends Base<String> {
          @Override @OnEnable public String covariant() { EVENTS.add("covariant"); return null; }
        }
        """, """
        @Component public class Silent extends Base<String> {
          @Override public void inherited() { EVENTS.add("never"); }
          @Override public Object covariant() { EVENTS.add("never"); return null; }
        }
        """);

        assertTrue(plugin.load() && plugin.enable());
        assertEquals(
                List.of("covariant", "inherited Child", "private Child", "private Silent"),
                events().stream().sorted().toList());
    }

    @Test
    void reloadSkipsComponentsThatWereNotEnabled() throws Exception {
        final var plugin = plugin("""
        @Component @RequiresExpr("false") public class Off {
          @OnReload public void reload() { EVENTS.add("off"); }
        }
        """, """
        @Component public class On {
          @OnReload public void reload() { EVENTS.add("on"); }
        }
        """);

        assertTrue(plugin.load() && plugin.enable());
        assertTrue(plugin.getInjector()
                .getInstance(ReloadServiceManager.class)
                .reload()
                .result());
        assertEquals(List.of("on"), events());
    }

    @Test
    void twoPrimaryImplementationsOfOneContractFailToLoad() throws Exception {
        final var plugin = plugin(
                "public interface Contract { }",
                "@Component @Primary public class One implements Contract { }",
                "@Component @Primary(Contract.class) public class Two implements Contract { }");

        assertFalse(plugin.load());
    }

    @Test
    void primaryAndExternalCanNameTheSameImplementation() throws Exception {
        final var plugin = plugin(
                "@Expose public interface Contract { }", "@External @Primary public class One implements Contract { }");

        assertTrue(plugin.load() && plugin.enable());
    }

    @Test
    void theExposedApiIsReleasedOnDisable() throws Exception {
        final var sources = List.of(
                "@Expose public interface Contract { }",
                "@Component @Primary public class One implements Contract { }");
        final var plugin = plugin("winter.expose.bypass-api=true", sources.toArray(String[]::new));
        final var getInstance = plugin.getClass()
                .getClassLoader()
                .loadClass("test.TestPluginAPI$Provider")
                .getMethod("getInstance");

        assertTrue(plugin.load() && plugin.enable());
        getInstance.invoke(null);
        assertTrue(plugin.disable());
        assertThrows(ReflectiveOperationException.class, () -> getInstance.invoke(null));

        final var restarted =
                (TestWinterPlugin) plugin.getClass().getDeclaredConstructor().newInstance();
        assertTrue(restarted.load() && restarted.enable());
        getInstance.invoke(null);
    }

    private static @NotNull List<String> events() {
        return List.copyOf(TestWinterPlugin.EVENTS);
    }

    private static @NotNull String disabling(final @NotNull String name, final @NotNull String body) {
        return "@Component public class %s { @OnDisable public void off() { %s } }".formatted(name, body);
    }

    private static @NotNull String ordered(final @NotNull String annotations, final @NotNull String name) {
        return """
        @Component %1$s public class %2$s {
          @OnEnable public void on() { EVENTS.add("%2$s on"); }
          @OnDisable public void off() { EVENTS.add("%2$s off"); }
        }
        """.formatted(annotations, name);
    }

    /** Leaves the plugin as it is on a server without the plugin that provides the class. */
    private void removeCompiledClass(final @NotNull String name) throws Exception {
        try (final var files = Files.walk(directory)) {
            for (final var file :
                    files.filter(path -> path.endsWith(name + ".class")).toList()) {
                Files.delete(file);
            }
        }
    }

    private @NotNull TestWinterPlugin plugin(final @NotNull String first, final String @NotNull ... others)
            throws Exception {
        final var hasProperties = first.startsWith("winter.");
        final var sources = new ArrayList<>(List.of(others));
        if (!hasProperties) {
            sources.addFirst(first);
        }
        sources.add("""
        @com.thewinterframework.plugin.WinterBootPlugin
        public class TestPlugin extends com.thewinterframework.runtime.TestWinterPlugin { }
        """);

        final var root = Files.createTempDirectory(directory, "plugin");
        final var output = Files.createDirectories(root.resolve("build/classes/java/main"));
        Files.writeString(root.resolve("build.gradle.kts"), "");
        final var resources = Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(resources.resolve("winter.properties"), hasProperties ? first : "");
        final var files = new ArrayList<Path>();
        for (final var source : sources) {
            final var name = source.replaceAll("(?s).*?public (?:abstract )?(?:class|interface) (\\w+).*", "$1");
            files.add(Files.writeString(root.resolve(name + ".java"), IMPORTS + source, StandardCharsets.UTF_8));
        }

        final var compiler = ToolProvider.getSystemJavaCompiler();
        final var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (final var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            final var task = compiler.getTask(
                    null,
                    manager,
                    diagnostics,
                    List.of(
                            "-classpath",
                            System.getProperty("java.class.path"),
                            "-d",
                            output.toString(),
                            "-parameters"),
                    null,
                    manager.getJavaFileObjectsFromPaths(files));
            task.setProcessors(List.of(new ExposeAnnotationProcessorAPI(), new WinterProcessor()));
            assertEquals(
                    Boolean.TRUE,
                    task.call(),
                    () -> diagnostics.getDiagnostics().toString());
        }
        final var loader = new URLClassLoader(
                new URL[] {output.toUri().toURL()}, getClass().getClassLoader());
        loaders.add(loader);
        return (TestWinterPlugin)
                loader.loadClass("test.TestPlugin").getDeclaredConstructor().newInstance();
    }
}
