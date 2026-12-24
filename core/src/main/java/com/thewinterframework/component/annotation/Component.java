package com.thewinterframework.component.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a Winter-managed component.
 *
 * <p>Use it for general classes, or a stereotype that names the role of the class, such as {@code @Service}. Place it
 * on your own annotation to create another stereotype. Components are singletons by default.
 */
@Target({ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Component {}
