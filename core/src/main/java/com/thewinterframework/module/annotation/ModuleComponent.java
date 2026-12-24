package com.thewinterframework.module.annotation;

import com.thewinterframework.component.annotation.Component;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A {@link Component} that is a {@link com.thewinterframework.plugin.module.PluginModule}. Winter discovers it, orders
 * it with the other modules and runs its lifecycle.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
public @interface ModuleComponent {}
