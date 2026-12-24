# Dependency injection

Winter uses Guice. `PaperWinterPlugin` creates the injector after module LOAD, using the platform bindings, discovered `PluginModule` instances, and the plugin itself as a Guice module.

## Built-in bindings

The Paper boot module binds the current instance as `WinterPlugin`, Bukkit `Plugin`, and `JavaPlugin`; its SLF4J `Logger`; and the plugin data directory as a `Path` qualified with `@DataFolder`. `ComponentModule` binds accepted component classes as singletons and exposes `ComponentManager` and `ReloadServiceManager`.

```java
@Component
public final class MessageStore {
    private final Path dataFolder;

    @Inject
    public MessageStore(@DataFolder final Path dataFolder) {
        this.dataFolder = dataFolder;
    }
}
```

`@Component` on a class binds its concrete type and, when it is the only component that implements an interface, that interface too.

## Bind an interface

An interface with one implementation needs nothing else:

```java
@Component
public final class SqlProfileRepository implements ProfileRepository {
}

@Component
public final class ProfileService {
    @Inject
    public ProfileService(final ProfileRepository repository) {
    }
}
```

This includes inherited interfaces and generic ones, so `Store<String>` and `Store<Integer>` are different contracts. Interfaces from `java`, `javax`, `jakarta`, and Guice packages are ignored, and abstract classes still need a binding.

When several components implement the interface, only the enabled ones count, so two components with opposite conditions work. If more than one remains, injecting the interface fails and the message lists them. Mark the default with `@Primary`. By default it chooses the first directly implemented interface; specify the intended interface when there is more than one:

```java
@Component
@Primary(ProfileRepository.class)
public final class SqlProfileRepository implements ProfileRepository {
}
```

A binding from `@Primary`, a provider, a module, or an external contract always wins over the automatic one.

## Inject every implementation

Inject `Set<T>` to receive every enabled component that implements the interface `T`, in component order. The set cannot be modified, and it is empty when there is none:

```java
@Component
public final class Checkout {
    private final Set<PaymentMethod> methods;

    @Inject
    public Checkout(final Set<PaymentMethod> methods) {
        this.methods = methods;
    }
}
```

The set creates its components, so they start before the class that receives it. If a module already binds that `Set<T>`, for example with `Multibinder`, Winter keeps the module's set.

For custom setup, implement `PluginModule.configure(Binder)` or override `PaperWinterPlugin.configure(Binder)`. Avoid declaring the same interface binding through multiple routes; Guice rejects duplicate explicit bindings. Two `@Primary` components for one interface stop the plugin from loading, with both classes in the message.

## Providers

A provider component can directly implement `com.google.inject.Provider<T>`. The provider handler reads its declared `Provider<T>` interface and binds `T` through that provider:

```java
@Component
public final class TokenProvider implements Provider<Token> {
    @Override
    public Token get() {
        return new Token();
    }
}
```

The class may also inherit `Provider<T>` from a base class, as long as `T` is a concrete type. The `@ProviderComponent` stereotype names the role and selects the handler explicitly.

## Injection timing

Plugin and module member injection happens after `Guice.createInjector`. Accepted components are instantiated in the component INJECTION phase during module ENABLE. Do not request `plugin.getInjector()` in `onPluginLoad`, module `onLoad`, LOAD conditions, or LOAD admission decisions. Runtime `@FileName` YAML bindings and `@Expose`/`@External` links are described in [Configuration](configuration.md) and [Exposed APIs and multi-module builds](expose-and-multi-module.md).
