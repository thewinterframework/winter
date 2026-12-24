# Conditions and decorators

Conditions determine whether a component joins a lifecycle phase. Decorators discover component annotations on types and methods and may add bindings or callbacks.

## Built-in conditions

```java
@Component
@RequiresPlugin("Vault")
public final class EconomyBridge {
}
```

`@RequiresPlugin` checks twice: at LOAD the plugin must be installed, and at ENABLE it must be running. If it is installed but not running, Winter skips the component and logs a warning, so declare it as a dependency that loads first. A failed LOAD condition prevents registration and binding. `@RequiresExpr("settings.enabled")` evaluates a JEXL boolean expression during ENABLE, after the injector exists. A failed ENABLE condition leaves the class bound, but Winter does not construct it, call its lifecycle methods, or schedule its tasks. It is still constructed if another component injects it.

Create a condition by annotating your annotation type with `@Requires(MyCondition.class)` and implementing `ComponentCondition`:

```java
public final class MyCondition implements ComponentCondition {
    @Override
    public Stage getStage() {
        return Stage.ENABLE;
    }

    @Override
    public boolean matches(final ConditionContext context, final Annotation annotation) {
        return true;
    }
}
```

Override `appliesTo(stage)` to evaluate a condition at both LOAD and ENABLE; `context.getStage()` tells them apart.

LOAD conditions are constructed reflectively because Guice does not yet exist. ENABLE conditions are obtained from Guice. `Stage.DISABLE` exists in the enum, but component admission currently evaluates conditions at LOAD and ENABLE. Use module or decorator cleanup for disable behavior.

## Built-in lifecycle decorators

`@OnEnable` and `@OnDisable` mark component methods for plugin enable and disable callbacks. `@OnReload` adds a method to `ReloadServiceManager.reload()`; code can also add a `Runnable` through `addOnReload`, even if no component declares `@OnReload`. A reload stops at the first failure and returns it, so check `reload().result()` before you tell the user that it worked. These methods follow component order (`@LoadAfter`, `@LoadBefore`, `@ComponentPriority`), and `@OnDisable` runs in reverse. The `after`/`before` arrays add constraints for a single method; constraints that contradict each other fail as a cycle. Methods inherited from a superclass also run, unless the component overrides them without the annotation.

If an `@OnEnable` method throws, the plugin fails to enable. If an `@OnDisable` method throws, the remaining ones still run and the failure is reported at the end.

Lifecycle annotations are method decorators, so the containing class still needs `@Component` or a component stereotype.

```java
@Component
public final class CacheComponent {
    @OnEnable
    public void start() {
    }

    @OnDisable
    public void stop() {
    }
}
```

`@Primary` is a type decorator that adds an interface binding; see [Dependency injection](dependency-injection.md). `@RepeatingTask` and `@ScheduledAt` are method decorators; see [Scheduling](scheduling.md).

## Define a decorator

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ComponentDecorator(AuditedHandler.class)
public @interface Audited {
}

public final class AuditedHandler implements ComponentDecoratorHandler<Audited> {
    @Override
    public Class<Audited> getAnnotationType() {
        return Audited.class;
    }

    @Override
    public void onDiscover(final Class<?> component, final AnnotatedMethodHandle<Audited> method) {
        // Record metadata for a later lifecycle callback.
    }
}
```

A decorator handler can reject a component with `decide(ComponentPhase, ComponentContext)`, discover type/method annotations, configure Guice, and receive plugin load/enable/disable callbacks. Admission runs before discovery side effects are committed. See [Extension points](extensions.md).
