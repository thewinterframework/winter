package com.thewinterframework.service.meta.lifecycle;

import org.jetbrains.annotations.NotNull;

/** Represents a lifecycle method. */
public interface LifeCycleMethod {

    /**
     * The service that this method is associated with.
     *
     * @return The service
     */
    @NotNull
    Class<?> service();

    /**
     * The services that should be called before this method.
     *
     * @return The method
     */
    Class<?> @NotNull [] before();

    /**
     * The services that should be called after this method.
     *
     * @return The method
     */
    Class<?> @NotNull [] after();
}
