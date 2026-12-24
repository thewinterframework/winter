# Testing

`winter-test` runs a plugin inside a unit test, without a server. It uses the real generated modules, components, conditions, injection, and lifecycle, so a test also finds a missing binding or a wrong condition. It works with any test framework.

```kotlin
dependencies {
    testImplementation("com.thewinterframework:winter-test:4.0.0")
}
```

The test classpath also needs what the plugin compiles against with `compileOnly`, such as the Paper API.

```java
@Test
void aNewPlayerCanCreateAHome() {
    try (final var test = WinterTest.of(HomesPlugin.class)
            .installed("Vault")
            .bind(HomeRepository.class, new MemoryHomeRepository())
            .without(PaperCommandModule.class)
            .start()) {
        assertTrue(test.get(HomeService.class).canCreate(player, "base"));

        test.scheduler().advance(Duration.ofMinutes(5));
        assertEquals(1, test.get(AutoSave.class).runs());
    }
}
```

`WinterTest.of` receives the `@WinterBootPlugin` class. `start()` loads and enables the plugin, and `close()` disables it. If the plugin does not start, `start()` throws an exception with the original failure as its cause.

| Builder method | Effect |
| --- | --- |
| `installed("Vault")` | The plugin counts as installed and running for `@RequiresPlugin`. Nothing else is installed. |
| `bind(type, instance)` | Replaces a binding with a fake or a mock. |
| `override(module)` | Replaces bindings with those of a Guice module. |
| `without(types...)` | Skips components or `PluginModule` classes. |
| `dataFolder(path)` | Uses that folder as the data folder. The default one is empty and is deleted at the end. |

While the plugin runs, use `get(type)`, `injector()`, `reload()`, `dataFolder()`, `scheduler()`, and `skipped()`, which lists the components that do not run [and why](conditions-and-decorators.md#why-a-component-does-not-run).

## Time

`TestScheduler` has no real time. Tasks, asynchronous or not, only run when the test calls `advance(duration)`, in order and on the test thread. `advance(Duration.ZERO)` runs what is already due. An exception from a task that you scheduled reaches the test; Winter logs those from `@RepeatingTask` methods, as on a server. `@ScheduledAt` compares the system clock, so test its method directly.

## What is not there

- The boot class is not created, so its hooks and its `configure` method do not run. Keep that work in components and modules.
- There is no Bukkit server or Velocity proxy. `Bukkit.getServer()` is `null`, and `Plugin`, `JavaPlugin`, and `ProxyServer` have no binding; add mocks with `bind` if a component injects them. The `WinterPlugin` of the test is not a `Plugin` either, so code that casts it fails: inject `Plugin` instead.
- Listeners are created but not registered. Call their methods with an event.
- Modules that need the platform, such as the command modules, must be skipped with `without`.
