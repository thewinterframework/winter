package com.thewinterframework.component;

import com.thewinterframework.number.NumberUtils;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.UnaryOperator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

/** Utility class for working with Adventure components. */
@SuppressWarnings("unused")
public final class ComponentUtils {

    // The registries below are static on purpose: they are the documented API of this utility, which has no injector.
    // Callers own what they register and remove it by closing the returned registration.

    /** The MiniMessage instance used for parsing and serializing components. */
    private static final @NotNull MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    /** The legacy component serializer for section components (§). */
    private static final @NotNull LegacyComponentSerializer LEGACY_SECTION_COMPONENT_SERIALIZER =
            LegacyComponentSerializer.legacySection();

    /** The legacy component serializer for ampersand components (&). */
    private static final @NotNull LegacyComponentSerializer LEGACY_AMPERSAND_COMPONENT_SERIALIZER =
            LegacyComponentSerializer.legacyAmpersand();

    /** The plain text component serializer. */
    private static final @NotNull PlainTextComponentSerializer PLAIN_TEXT_COMPONENT_SERIALIZER =
            PlainTextComponentSerializer.plainText();

    /** The global tag resolvers, which are used when parsing MiniMessage components. */
    private static final @NotNull Collection<TagResolver> GLOBAL_TAG_RESOLVERS = new CopyOnWriteArrayList<>();

    /** The component resolvers, which are used to resolve objects into components. */
    private static final @NotNull Map<Class<?>, ComponentResolver<?>> COMPONENT_RESOLVERS = new ConcurrentHashMap<>();

    /** The component modifiers, which are used to modify components after they are resolved. */
    private static final @NotNull Collection<UnaryOperator<Component>> COMPONENT_MODIFIERS =
            new CopyOnWriteArraySet<>();

    private ComponentUtils() {}

    /** A registration owned by the caller and removed when closed. */
    @FunctionalInterface
    public interface Registration extends AutoCloseable {
        @Override
        void close();
    }

    /**
     * Registers a global tag resolver until the returned registration is closed.
     *
     * @param tagResolver the resolver to register
     * @return the owned registration
     */
    public static @NotNull Registration registerGlobalTagResolver(final @NotNull TagResolver tagResolver) {
        GLOBAL_TAG_RESOLVERS.add(tagResolver);
        return () -> GLOBAL_TAG_RESOLVERS.remove(tagResolver);
    }

    /**
     * Adds a global tag resolver.
     *
     * @param tagResolver The tag resolver to add.
     */
    public static void addGlobalTagResolver(final @NotNull TagResolver tagResolver) {
        GLOBAL_TAG_RESOLVERS.add(tagResolver);
    }

    /**
     * Registers a resolver and restores the previous resolver when closed, if it has not been replaced again.
     *
     * @param clazz the resolved type
     * @param resolver the resolver to register
     * @param <T> the resolved type
     * @return the owned registration
     */
    public static <T> @NotNull Registration registerComponentResolver(
            final @NotNull Class<T> clazz, final @NotNull ComponentResolver<T> resolver) {
        final var previous = COMPONENT_RESOLVERS.put(clazz, resolver);
        return () -> {
            if (previous == null) {
                COMPONENT_RESOLVERS.remove(clazz, resolver);
            } else {
                COMPONENT_RESOLVERS.replace(clazz, resolver, previous);
            }
        };
    }

    /**
     * Adds a component resolver.
     *
     * @param clazz The class to resolve.
     * @param resolver The resolver to add.
     * @param <T> The type of the class to resolve.
     */
    public static <T> void addComponentResolver(
            final @NotNull Class<T> clazz, final @NotNull ComponentResolver<T> resolver) {
        COMPONENT_RESOLVERS.put(clazz, resolver);
    }

    /**
     * Registers a modifier until the returned registration is closed.
     *
     * @param modifier the modifier to register
     * @return the owned registration
     */
    public static @NotNull Registration registerComponentModifier(final @NotNull UnaryOperator<Component> modifier) {
        final var added = COMPONENT_MODIFIERS.add(modifier);
        return () -> {
            if (added) {
                COMPONENT_MODIFIERS.remove(modifier);
            }
        };
    }

    /**
     * Adds a component modifier.
     *
     * @param modifier The modifier to add.
     */
    public static void addComponentModifier(final @NotNull UnaryOperator<Component> modifier) {
        COMPONENT_MODIFIERS.add(modifier);
    }

    /**
     * Serializes a component into a MiniMessage string.
     *
     * @param component The component to serialize.
     * @return The serialized MiniMessage string.
     */
    public static @NotNull String miniMessage(final @NotNull Component component) {
        return MINI_MESSAGE.serialize(component);
    }

    /**
     * Serializes multiple components into MiniMessage strings.
     *
     * @param components The components to serialize.
     * @return The serialized MiniMessage strings.
     */
    public static @NotNull List<String> miniMessage(final @NotNull Collection<Component> components) {
        return components.stream().map(ComponentUtils::miniMessage).toList();
    }

    /**
     * Parses a MiniMessage string into a component.
     *
     * @param message The message to parse.
     * @param applyModifiers Whether to apply component modifiers.
     * @param tagResolvers The tag resolvers to use.
     * @return The parsed component.
     */
    public static @NotNull Component miniMessage(
            final @NotNull String message, final boolean applyModifiers, final @NotNull TagResolver... tagResolvers) {
        final var component = MINI_MESSAGE.deserialize(
                message,
                TagResolver.builder()
                        .resolvers(GLOBAL_TAG_RESOLVERS)
                        .resolvers(tagResolvers)
                        .build());
        return applyModifiers ? applyModifiers(component) : component;
    }

    /**
     * Parses a MiniMessage string into a component.
     *
     * @param message The message to parse.
     * @param tagResolvers The tag resolvers to use.
     * @return The parsed component.
     */
    public static @NotNull Component miniMessage(
            final @NotNull String message, final @NotNull TagResolver... tagResolvers) {
        return miniMessage(message, false, tagResolvers);
    }

    /**
     * Parses multiple MiniMessage strings into components.
     *
     * @param messages The messages to parse.
     * @param applyModifiers Whether to applycomponent modifiers.
     * @param tagResolvers The tag resolvers to use.
     * @return The parsed components.
     */
    public static @NotNull List<Component> miniMessage(
            final @NotNull Collection<String> messages,
            final boolean applyModifiers,
            final @NotNull TagResolver... tagResolvers) {
        return messages.stream()
                .map(line -> miniMessage(line, applyModifiers, tagResolvers))
                .toList();
    }

    /**
     * Parses multiple MiniMessage strings into components.
     *
     * @param messages The messages to parse.
     * @param tagResolvers The tag resolvers to use.
     * @return The parsed components.
     */
    public static @NotNull List<Component> miniMessage(
            final @NotNull Collection<String> messages, final @NotNull TagResolver... tagResolvers) {
        return miniMessage(messages, false, tagResolvers);
    }

    /**
     * Serializes a string into a legacy section string. This is a string where color codes are prefixed with §. For
     * example, §cHello §fworld.
     *
     * @param message The message to serialize.
     * @return The serialized legacy section component.
     */
    public static @NotNull Component legacySection(final @NotNull String message, final boolean applyModifiers) {
        final var component = LEGACY_SECTION_COMPONENT_SERIALIZER.deserialize(message);
        return applyModifiers ? applyModifiers(component) : component;
    }

    /**
     * Serializes a string into a legacy section string. This is a string where color codes are prefixed with §. For
     * example, §cHello §fworld.
     *
     * @param message The message to serialize.
     * @return The serialized legacy section component.
     */
    public static @NotNull Component legacySection(final @NotNull String message) {
        return legacySection(message, false);
    }

    /**
     * Serializes multiple strings into legacy section components.
     *
     * @param messages The messages to serialize.
     * @param applyModifiers Whether to apply component modifiers.
     * @return The serialized legacy section components.
     */
    public static @NotNull List<Component> legacySection(
            final @NotNull Collection<String> messages, final boolean applyModifiers) {
        return messages.stream()
                .map(line -> legacySection(line, applyModifiers))
                .toList();
    }

    /**
     * Serializes multiple strings into legacy section components.
     *
     * @param messages The messages to serialize.
     * @return The serialized legacy section components.
     */
    public static @NotNull List<Component> legacySection(final @NotNull Collection<String> messages) {
        return legacySection(messages, false);
    }

    /**
     * Serializes a component into a legacy section string. This is a string where color codes are prefixed with §. For
     * example, §cHello §fworld.
     *
     * @param component The component to serialize.
     * @return The serialized legacy section component.
     */
    public static @NotNull String legacySection(final @NotNull Component component) {
        return LEGACY_SECTION_COMPONENT_SERIALIZER.serialize(component);
    }

    /**
     * Serializes a string into a legacy ampersand string. This is a string where color codes are prefixed with
     * ampersand.
     *
     * @param message The message to serialize.
     * @param applyModifiers Whether to apply component modifiers.
     * @return The serialized legacy ampersand component.
     */
    public static @NotNull Component legacyAmpersand(final @NotNull String message, final boolean applyModifiers) {
        final var component = LEGACY_AMPERSAND_COMPONENT_SERIALIZER.deserialize(message);
        return applyModifiers ? applyModifiers(component) : component;
    }

    /**
     * Serializes a string into a legacy ampersand string. This is a string where color codes are prefixed with
     * ampersand.
     *
     * @param message The message to serialize.
     * @return The serialized legacy ampersand component.
     */
    public static @NotNull Component legacyAmpersand(final @NotNull String message) {
        return legacyAmpersand(message, false);
    }

    /**
     * Serializes multiple strings into legacy ampersand components.
     *
     * @param messages The messages to serialize.
     * @param applyModifiers Whether to applycomponent modifiers.
     * @return The serialized legacy ampersand components.
     */
    public static @NotNull List<Component> legacyAmpersand(
            final @NotNull Collection<String> messages, final boolean applyModifiers) {
        return messages.stream()
                .map(line -> legacyAmpersand(line, applyModifiers))
                .toList();
    }

    /**
     * Serializes multiple strings into legacy ampersand components.
     *
     * @param messages The messages to serialize.
     * @return The serialized legacy ampersand components.
     */
    public static @NotNull List<Component> legacyAmpersand(final @NotNull Collection<String> messages) {
        return legacyAmpersand(messages, false);
    }

    /**
     * Serializes a component into a legacy ampersand string. This is a string where color codes are prefixed with
     * ampersand.
     *
     * @param component The component to serialize.
     * @return The serialized legacy ampersand component.
     */
    public static @NotNull String legacyAmpersand(final @NotNull Component component) {
        return LEGACY_AMPERSAND_COMPONENT_SERIALIZER.serialize(component);
    }

    /**
     * Serializes a component into a plain text string. This is a string where all formatting is removed.
     *
     * @param component The component to serialize.
     * @return The serialized plain text component.
     */
    public static @NotNull String plainText(final @NotNull Component component) {
        return PLAIN_TEXT_COMPONENT_SERIALIZER.serialize(component);
    }

    /**
     * Serializes multiple components into plain text strings.
     *
     * @param components The components to serialize.
     * @return The serialized plain text components.
     */
    public static @NotNull List<String> plainText(final @NotNull Collection<Component> components) {
        return components.stream().map(ComponentUtils::plainText).toList();
    }

    /**
     * Serializes a string into a plain text component. This is a component where all formatting is removed.
     *
     * @param message The message to serialize.
     * @return The serialized plain text component.
     */
    public static @NotNull Component plainText(final @NotNull String message, final boolean applyModifiers) {
        final var component = PLAIN_TEXT_COMPONENT_SERIALIZER.deserialize(message);
        return applyModifiers ? applyModifiers(component) : component;
    }

    /**
     * Serializes a string into a plain text component. This is a component where all formatting is removed.
     *
     * @param message The message to serialize.
     * @return The serialized plain text component.
     */
    public static @NotNull Component plainText(final @NotNull String message) {
        return plainText(message, false);
    }

    /**
     * Resolves an object into a component.
     *
     * @param object The object to resolve.
     * @return The resolved component.
     */
    @SuppressWarnings("unchecked")
    public static @NotNull Component resolve(final @NotNull Object object) {
        switch (object) {
            case final Component component -> {
                return component;
            }
            case final String s -> {
                return Component.text(s);
            }
            case final Number number -> {
                if (number instanceof final Double decimal) {
                    return Component.text(NumberUtils.formatNumber(decimal, 2));
                } else {
                    return Component.text(number.toString());
                }
            }
            case final Iterable<?> objects -> {
                final var builder = new ComponentJoiner(Component.text(", "));
                for (final var o : objects) {
                    builder.append(resolve(o));
                }
                return builder.component();
            }
            default -> {
                final var resolver = (ComponentResolver<Object>)
                        COMPONENT_RESOLVERS.getOrDefault(object.getClass(), ComponentResolver.DEFAULT);
                return resolver.resolve(object);
            }
        }
    }

    /**
     * Resolves multiple objects into components.
     *
     * @param objects The objects to resolve.
     * @return The resolved components.
     */
    public static @NotNull Component[] resolveMany(final @NotNull Object... objects) {
        final var components = new Component[objects.length];
        for (var i = 0; i < objects.length; i++) {
            components[i] = resolve(objects[i]);
        }
        return components;
    }

    private static @NotNull Component applyModifiers(final @NotNull Component component) {
        var modifiedComponent = component;
        for (final var modifier : COMPONENT_MODIFIERS) {
            modifiedComponent = modifier.apply(modifiedComponent);
        }
        return modifiedComponent;
    }
}
