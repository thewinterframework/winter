package com.thewinterframework.provider.annotation;

import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.component.annotation.HandledBy;
import com.thewinterframework.provider.handler.ProviderComponentHandler;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A {@link Component} that creates instances of another type. The class must directly implement
 * {@link com.google.inject.Provider}, and Winter binds the provided type to it.
 */
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Component
@HandledBy(ProviderComponentHandler.class)
public @interface ProviderComponent {}
