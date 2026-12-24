package com.thewinterframework.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.inject.Guice;
import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import com.thewinterframework.service.ReloadServiceManager;
import com.thewinterframework.service.annotation.lifecycle.OnEnable;
import com.thewinterframework.service.annotation.lifecycle.OnReload;
import com.thewinterframework.service.annotation.scheduler.ScheduledAt;
import com.thewinterframework.service.decorator.lifecycle.OnEnableDecoratorHandler;
import com.thewinterframework.service.decorator.scheduler.SingleScheduledAtDecoratorHandler;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ComponentDecoratorDiscoveryTest {

    @Test
    void discoversLifecycleAndSingleScheduleDecoratorsOnAnyComponent() throws Exception {
        final var manager = new ComponentManager();
        final var descriptor = ComponentDescriptor.from(DecoratedComponent.class);
        manager.registerComponent(new ComponentContext(null, descriptor), List.of());

        assertNotNull(manager.getDecorator(OnEnableDecoratorHandler.class));
        assertNotNull(manager.getDecorator(SingleScheduledAtDecoratorHandler.class));
    }

    @Test
    void reloadsWithoutRunningThePluginPhases() throws Exception {
        final var manager = new ComponentManager();
        final var plugin = (WinterPlugin) Proxy.newProxyInstance(
                WinterPlugin.class.getClassLoader(),
                new Class<?>[] {WinterPlugin.class},
                (proxy, method, arguments) -> Guice.createInjector());
        manager.registerComponent(new ComponentContext(plugin, ComponentDescriptor.from(Reloadable.class)), List.of());
        manager.loadDecorators(plugin);
        Reloadable.reloads = 0;

        assertTrue(new ReloadServiceManager(manager, plugin).reload().result());
        assertEquals(1, Reloadable.reloads);
    }

    @Test
    void runsReloadCallbacksWhenNoComponentDeclaresOnReload() {
        final var reloads = new ReloadServiceManager(new ComponentManager(), null);
        final var calls = new AtomicInteger();
        reloads.addOnReload(getClass(), calls::incrementAndGet);

        assertTrue(reloads.reload().result());
        assertEquals(1, calls.get());
    }

    @Component
    static final class Reloadable {

        private static int reloads;

        @OnReload
        void reload() {
            reloads++;
        }
    }

    @Component
    private static final class DecoratedComponent {

        @OnEnable
        void enable() {}

        @ScheduledAt(hour = "12")
        void schedule() {}
    }
}
