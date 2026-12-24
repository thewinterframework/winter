# Exposed APIs and multi-module builds

`@Expose` shares a service: every plugin that injects the contract receives the **same instance**, owned by the plugin that exposes it. `@External` publishes a component implementation that **each consumer creates for itself**. Winter generates the API interface, its Guice-backed implementation, the modules that connect both sides, and the indexes they need.

| You want | Use |
| --- | --- |
| Other plugins to call your running service (economy, homes, a connection pool) | `@Expose` on the contract |
| Each plugin to have its own copy of a helper (serializers, command policy) | `@External` on the implementation |

## Use a service of another plugin

The provider only declares the contract in its API module. Its boot class is `example.economy.EconomyPlugin`, and the API module's `winter.properties` names that same package and plugin.

```java
@Expose
public interface EconomyService {
}
```

The consumer adds the API artifact and injects the contract. No module or annotation is needed:

```kotlin
dependencies {
    compileOnly("example:economy-api:1.0.0")
    annotationProcessor("example:economy-api:1.0.0")
}
```

```java
@Component
public final class ShopService {
    @Inject
    public ShopService(final EconomyService economy) {
    }
}
```

Declare the provider in `paper-plugin.yml` or `@Plugin` as a dependency that loads first and whose classes are visible to the consumer. Things to know:

- The service is looked up when it is injected, so exposed services you do not use cost nothing.
- If the provider is installed but not enabled yet, injecting its service fails with a message naming its API.
- If an optional provider is not installed, its bindings are skipped. Components that use its types still need `@RequiresPlugin` or an equivalent guard.
- A contract the consumer already receives from an `@External` implementation keeps that binding. Any other binding for the same contract is a Guice duplicate.
- Contracts that are not public, or not on the consumer's compile classpath, are skipped with a compiler note.

## Export an implementation with `@External`

This example publishes an implementation that the consumer creates in its own injector.

```text
settings.gradle.kts
api/src/main/resources/winter.properties
api/src/main/java/example/api/ProfileRepository.java
implementation/src/main/java/example/impl/SqlProfileRepository.java
consumer/src/main/java/example/consumer/ConsumerPlugin.java
```

In `api/src/main/resources/winter.properties`:

```properties
winter.project.type=API
winter.plugin.package=example.consumer
winter.plugin.name=ConsumerPlugin
```

In `api/src/main/java/example/api/ProfileRepository.java`:

```java
package example.api;

@Expose
public interface ProfileRepository {
    Profile find(UUID playerId);
}
```

The API module's processor generates `example.consumer.ConsumerPluginAPI` with a `getProfileRepository()` method. The generated API name and package must match the consumer boot class when the consumer uses the generated `ExposeAPIModule`.

In the implementation module:

```java
package example.impl;

@External
public final class SqlProfileRepository implements ProfileRepository {
    // Implement find(UUID).
}
```

`@External` already implies `@Component`. A component may directly implement an `@Expose` interface or inherit it through a superclass or interface. Only exposed **interfaces** receive automatic contract-to-implementation Guice links. Multiple external implementations of the same contract are rejected.

The consumer boot class:

```java
package example.consumer;

@WinterBootPlugin
public final class ConsumerPlugin extends PaperWinterPlugin {
}
```

Use normal compile/runtime dependencies **and** annotation processor dependencies in the consumer:

```kotlin
dependencies {
    implementation("com.thewinterframework:paper:4.0.0")
    annotationProcessor("com.thewinterframework:paper:4.0.0")

    implementation(project(":api"))
    implementation(project(":implementation"))
    annotationProcessor(project(":implementation"))
}
```

The API and implementation modules also need Winter on their own annotation processor paths. The API module uses `winter.project.type=API`; the implementation module uses `IMPL` or the default. Exclude `winter.properties` from each runtime artifact as shown in [Configuration](configuration.md).

## Generated behavior

The API artifact contains `META-INF/winter/exposed-services.index`, which maps each contract to its generated API. The consumer processor reads it and generates `ExposedServicesModule`. The plugin that owns the API skips its own contracts.

The implementation artifact contains `META-INF/winter/components.index` entries for its external components and exposed contract bindings. The consumer processor reads those indexes, adds the external components to its component wire, and wires `ExternalBindingsModule`. Guice can then inject `ProfileRepository` into consumer components. The generated `ExposeAPIModule` binds `ConsumerPluginAPI` to `DefaultConsumerPluginAPI` and sets `ConsumerPluginAPI.Provider` when enabled.

`@External` creates Guice bindings, and therefore separate instances, in the **consumer's** injector. The producer implementation jar must be visible to the consumer at runtime. If a producer is present only at compile time, startup will fail while loading classes or resources.

## Single-module API

If an API and boot plugin are compiled together, set `winter.expose.bypass-api=true` in that module's `winter.properties`. The API generator derives the package and name from `@WinterBootPlugin`; no separate `API` module is required. This setting applies to compile-time generation only.

## Diagnostics

- `<Name>API is not available`: the provider is not enabled yet or failed to enable; declare it as a dependency that loads first.
- Missing generated API: verify `@Expose`, the processor dependency, and `winter.project.type` or `winter.expose.bypass-api`.
- Missing external component: verify `@External`, producer compilation, and the implementation artifact on the consumer's annotation processor path.
- `ClassNotFoundException` at runtime: make the implementation artifact visible to the plugin class loader.
- Guice duplicate binding: choose one implementation per exposed interface and avoid binding the same contract manually.
