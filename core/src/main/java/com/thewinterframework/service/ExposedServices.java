package com.thewinterframework.service;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/** Runtime support for the generated module that binds services exposed by other plugins. */
@ApiStatus.Internal
public final class ExposedServices {

    private ExposedServices() {}

    /**
     * Checks whether an exposed API can be loaded, so a missing optional plugin does not break its consumers.
     *
     * @param consumer the generated consumer module, whose class loader is used
     * @param apiName the binary name of the generated API interface
     * @return whether the API is visible to the consumer
     */
    public static boolean isAvailable(final @NotNull Class<?> consumer, final @NotNull String apiName) {
        try {
            Class.forName(apiName, false, consumer.getClassLoader());
            return true;
        } catch (final ClassNotFoundException missing) {
            return false;
        }
    }
}
