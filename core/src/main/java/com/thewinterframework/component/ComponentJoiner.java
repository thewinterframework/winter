package com.thewinterframework.component;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.jetbrains.annotations.NotNull;

/** Utility class for joining components with a delimiter. */
@SuppressWarnings("unused")
public class ComponentJoiner {

    /** The delimiter to use when joining components. */
    private final @NotNull Component delimiter;

    /** The result of the join operation. */
    private @NotNull Component result = Component.empty();

    private boolean empty = true;

    /**
     * Creates a new component joiner with the given delimiter.
     *
     * @param delimiter The delimiter to use.
     */
    public ComponentJoiner(final @NotNull Component delimiter) {
        this.delimiter = delimiter;
    }

    /**
     * Creates a new component joiner with newlines as the delimiter.
     *
     * @param components The components to join.
     */
    public static @NotNull Component newLine(final @NotNull List<Component> components) {
        return Component.join(JoinConfiguration.newlines(), components);
    }

    /**
     * Appends a component to the joiner.
     *
     * @param component The component to append.
     * @return The component joiner.
     */
    public @NotNull ComponentJoiner append(final @NotNull Component component) {
        if (empty) {
            result = component;
            empty = false;
        } else {
            result = result.append(delimiter).append(component);
        }

        return this;
    }

    /** @return The joined component. */
    public @NotNull Component component() {
        return result;
    }

    /** @return Whether the joiner is empty. */
    public boolean isEmpty() {
        return empty;
    }
}
