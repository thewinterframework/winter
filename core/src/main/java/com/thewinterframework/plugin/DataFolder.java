package com.thewinterframework.plugin;

import static java.lang.annotation.RetentionPolicy.RUNTIME;

import com.google.inject.BindingAnnotation;
import java.lang.annotation.Retention;

/** Represents the data folder of the plugin. */
@BindingAnnotation
@Retention(RUNTIME)
public @interface DataFolder {}
