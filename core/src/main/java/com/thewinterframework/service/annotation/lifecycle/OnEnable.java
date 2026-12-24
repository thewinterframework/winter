package com.thewinterframework.service.annotation.lifecycle;

import com.thewinterframework.component.decorator.ComponentDecorator;
import com.thewinterframework.service.decorator.lifecycle.OnEnableDecoratorHandler;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a method to be executed when the service is enabled. */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@ComponentDecorator(OnEnableDecoratorHandler.class)
public @interface OnEnable {

    /**
     * Runs this method after the enable methods of other components. By default, methods follow component order.
     *
     * @return The components that must be enabled before this one
     */
    Class<?>[] after() default {};
}
