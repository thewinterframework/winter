package com.thewinterframework.service.annotation.lifecycle;

import com.thewinterframework.service.annotation.Service;
import com.thewinterframework.component.decorator.ComponentDecorator;
import com.thewinterframework.service.decorator.lifecycle.OnDisableDecoratorHandler;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Indicates that a method should be called when the plugin is disabled.
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@ComponentDecorator(OnDisableDecoratorHandler.class)
public @interface OnDisable {

  /**
   * Runs this method before the disable methods of other components. By default, components are disabled in the
   * opposite of component order.
   *
   * @return The components that must be disabled after this one
   */
  Class<?>[] before() default {};
}
