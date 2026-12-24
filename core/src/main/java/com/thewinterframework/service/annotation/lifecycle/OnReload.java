package com.thewinterframework.service.annotation.lifecycle;

import com.thewinterframework.component.decorator.ComponentDecorator;
import com.thewinterframework.service.decorator.lifecycle.OnReloadDecoratorHandler;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a method to be executed when the service is reloaded. */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@ComponentDecorator(OnReloadDecoratorHandler.class)
public @interface OnReload {
    /**
     * Runs this method after the reload methods of other components.
     *
     * @return The components that must be reloaded before this one
     */
    Class<?>[] after() default {};

    /**
     * Runs this method before the reload methods of other components.
     *
     * @return The components that must be reloaded after this one
     */
    Class<?>[] before() default {};
}
