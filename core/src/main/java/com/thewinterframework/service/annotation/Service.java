package com.thewinterframework.service.annotation;

import com.thewinterframework.component.annotation.Component;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A {@link Component} that holds application logic. It behaves exactly like {@code @Component}; the name tells readers
 * what the class is for.
 */
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Component
public @interface Service {}
