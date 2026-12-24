# Migration

## From Winter 3 to Winter 4

Winter 4 is in development on the `4.0.0` branch.

1. **Shared services:** `@Expose` contracts are now bound in consumers automatically. When you rebuild an API module with Winter 4, delete the hand-written `@External` module that forwards `<Name>API.Provider.getInstance()`; keeping it causes a Guice duplicate binding. Rebuild its consumers with Winter 4 in the same release. An API still built with Winter 3 has no new index, so its hand-written module keeps working.
2. **API not ready:** `<Name>API.Provider.getInstance()` now throws `IllegalStateException`, as documented, instead of `NullPointerException`.
3. **Expressions fail loudly:** a misspelled property or method used to become `null`, which made `@RequiresExpr` skip the component silently. It now throws `IllegalArgumentException`. Missing map and YAML keys are still `null`; use `?.` to read through them.
4. **Expressions only read:** assignments, loops, lambdas, `new`, and JDK reflection are rejected.
5. **Custom `ExpressionResolver`:** implement `addContextSupplier`.
6. **Enable failures stop the plugin:** an `@OnEnable` method that throws used to be logged while the plugin stayed enabled. The plugin now fails to enable. Catch the exception yourself if the failure is acceptable.
7. **Lifecycle order:** `@OnEnable` and `@OnReload` run after those of the injected components and otherwise follow component order; `@OnDisable` is the reverse. They used to follow class names. A `@LoadAfter` that only repeats a constructor parameter can go.
8. **Conditions are honored:** a component with a false `@RequiresExpr` is no longer constructed, enabled, or scheduled. `@RequiresPlugin` now works on Paper, so components it wrongly skipped will start running. Conditions on plugin modules, ignored until now, also apply.
9. **Inherited methods:** annotated methods of superclasses now run. Remove manual `super` calls that would run them twice.
10. **Duplicate `@Primary`:** two components for one interface now stop the plugin from loading.
11. **Addons:** use `configuration` 4.0.0 and `command` 5.0.0. The versions made for Winter 3 are not tested with Winter 4.
12. **Nullness:** `WinterPlugin.getInjector()` is now `@Nullable`. Java code only sees IDE warnings; Kotlin code must handle `null` to compile.
13. **Stereotypes:** `@Service`, `@ListenerComponent`, `@ProviderComponent`, and `@ModuleComponent` are no longer deprecated. Keep them where they name the role of a class. `@CommandComponent` from `command` 5.0.0 is now a stereotype too; see [its migration notes](https://github.com/thewinterframework/command/blob/5.0.0/README.md#migration-from-command-4x).
14. **Custom platform code:** implement `PlatformPluginManager.isPluginInstalled`, `SchedulerMethod.service`, and pass a `Stage` to `ConditionContext`. `ComponentManager.enableDecorators` takes the enabled components and their dependencies, and `ScheduledAtMethod.ParsedScheduledAtTime` and `LifeCycleDecoratorHandler.executeInternally` are gone. `PluginComponentModule` and its generated `ModuleComponentListWire` are gone too; `ComponentMetadataProcessor` already registers every module.
15. **Component annotations in modules:** `@OnEnable`, `@Primary`, `@HandledBy`, and similar annotations in a `PluginModule` never worked and are now a compile error.
16. **Automatic interfaces:** the only component that implements an interface is bound to it, so most `@Primary` annotations can go. Existing bindings win and need no change. A plugin class that overrides `createInjector()` must call `ComponentInjector.create` to keep this.
17. **Removed types:** implement `PluginModule` instead of `ProcessorModule`. `ListenerModule`, `ProviderModule`, and `FieldProcessor` are gone; components already register listeners and providers.

## From Winter 2 to Winter 3

Winter 3 unifies services, listeners, providers, and plugin modules under `@Component`. This is a source-level breaking change for code that used attributes on the 3.0 preview component annotation.

| Previous declaration | Winter 3 declaration |
| --- | --- |
| `@Service` | `@Component` |
| `@ListenerComponent` | `@Component` on a Bukkit `Listener` |
| `@ProviderComponent` | `@Component` on a direct `Provider<T>` implementation |
| `@ModuleComponent` | `@Component` on a `PluginModule` |
| `@Component(order = n)` | `@Component @ComponentPriority(n)` |
| `@Component(after = A.class)` | `@Component @LoadAfter(A.class)` |
| `@Component(before = B.class)` | `@Component @LoadBefore(B.class)` |
| `@Component(async = false)` | `@Component @SyncLoading` |
| `@Component(async = true)` | `@Component` (parallel by default) |
| `@Component(scope = EXTERNAL)` | `@External` |
| `@Component(handlers = H.class)` | `@Component @HandledBy(H.class)` |
| `@Component(interceptors = I.class)` | `@Component @InterceptedBy(I.class)` |
| Compiler `-Aplugin.*` / `-Abypass.api` | Module-local `src/main/resources/winter.properties` |

The previous service/listener/provider/module annotations keep working, so the first four rows are optional. Winter 3 deprecated them; Winter 4 does not. The unused `ServiceManager`, `ServiceModule`, and `ServiceDecorator` APIs were removed; inject `ComponentManager` and implement `ComponentDecoratorHandler` instead. `WinterAnnotationProcessor` remains a compatibility interface for compile-time extensions; new extensions should implement `WinterProcessorExtension`.

### Behavior changes to check

1. **Threading:** independent components and modules now run in parallel by default. Add `@SyncLoading` for main-thread work and for calls that reach Bukkit/Paper indirectly. The compiler's source scan detects only direct references.
2. **Admission:** compile-time and runtime interceptors can discard components. A LOAD/INJECTION discard prevents binding; an ENABLE discard prevents enable/disable callbacks but leaves the earlier binding in place.
3. **Cleanup:** legacy processor modules disable only components that reached ENABLE. Release resources acquired in module LOAD from the module's `onDisable` hook.
4. **Exports:** use `@External` on implementations and `@Expose` on public interfaces to publish automatic Guice links. Keep producer artifacts available on the consumer's annotation processor path and runtime class loader.
5. **Configuration:** exclude `winter.properties` from runtime resources. Keep Java `-parameters` if a separate command library needs reflected parameter names.

Run `./gradlew clean build`, inspect the generated classes/indexes, then test plugin startup and shutdown on the target Paper server. The [Troubleshooting](troubleshooting.md) guide maps common failures to those stages.
