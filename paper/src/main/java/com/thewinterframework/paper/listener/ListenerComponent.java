package com.thewinterframework.paper.listener;

import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.component.annotation.HandledBy;
import com.thewinterframework.component.annotation.SyncLoading;
import com.thewinterframework.paper.listener.handler.ListenerComponentHandler;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A {@link Component} that listens to Bukkit events. The class must implement {@link org.bukkit.event.Listener}. Winter
 * registers it when the plugin enables, unregisters it on disable, and always loads it synchronously.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
@HandledBy(ListenerComponentHandler.class)
@SyncLoading
public @interface ListenerComponent {}
