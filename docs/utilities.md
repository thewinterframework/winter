# Text, expressions, and utilities

Winter includes helpers that are independent of the component discovery mechanism.

## Adventure components

`ComponentUtils` parses and serializes MiniMessage, legacy `§` and `&` formats, and plain text. It resolves strings, numbers, iterables, Adventure `Component` instances, and custom types into components. `ComponentJoiner` joins multiple components with a chosen delimiter; `Tags` contains common tag helpers.

```java
final Component title = ComponentUtils.miniMessage("<gold>Welcome</gold>");
final String plain = ComponentUtils.plainText(title);
```

Register a global MiniMessage tag resolver, object resolver, or component modifier with the `register...` methods. They return `ComponentUtils.Registration`, an `AutoCloseable` you should close during plugin shutdown. Close resolver overrides in reverse registration order to restore the previous resolver correctly. The older `add...` methods remain but do not return an ownership handle.

```java
private ComponentUtils.Registration registration;

void install(final TagResolver resolver) {
    registration = ComponentUtils.registerGlobalTagResolver(resolver);
}

void remove() {
    if (registration != null) {
        registration.close();
    }
}
```

## Expressions

`WinterPlugin.getExpressionResolver()` defaults to `JexlExpressionResolver`. It evaluates JEXL expressions against named contexts and converts the result to the requested type. You can call `addContext(name, value)`, `addContextSupplier(name, supplier)`, and `addConverter(source, target, converter)`. Use the supplier for values that are replaced on reload, because it is read on every evaluation. A converter also applies to subtypes of its source. The default resolver includes number, boolean, `TimeUnit` (any case), and MiniMessage-to-Adventure conversions. `YamlConfig.configuration` adds its YAML wrapper as a context under the file name.

Expressions power `@RequiresExpr`, `@RepeatingTask`, and `@ScheduledAt`. They are evaluated at the phase indicated by each feature. A `@RepeatingTask` interval is read once, when the task is scheduled.

The default JEXL resolver only reads values:

- An unknown variable, property, or method fails with the expression in the message. A missing map or YAML key evaluates to `null`; use `?.` to read through it: `config.shop?.limit`.
- Assignments, loops, lambdas, annotations, pragmas, and `new` are rejected.
- Plugin and library types are available. JDK types are limited to JEXL's restricted set plus `java.time`, which blocks reflection, processes, and class loading.

## Time and small helpers

`TimeUnit` includes Minecraft `TICKS` alongside Java-style temporal units. A tick is 50 milliseconds. `toTicks(amount)` uses exact integer arithmetic, truncates fractional ticks toward zero, and throws on overflow. `NumberUtils` formats numeric text; `Tuple` is a small value pair. These utilities do not create scheduler tasks by themselves; use [Scheduling](scheduling.md) for execution.
