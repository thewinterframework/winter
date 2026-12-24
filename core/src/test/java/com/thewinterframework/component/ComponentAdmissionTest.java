package com.thewinterframework.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.thewinterframework.component.admission.ComponentDecision;
import com.thewinterframework.component.admission.SkippedComponent;
import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.component.annotation.InterceptedBy;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.decorator.ComponentDecorator;
import com.thewinterframework.component.decorator.ComponentDecoratorHandler;
import com.thewinterframework.component.interceptor.ComponentInterceptor;
import com.thewinterframework.component.lifecycle.ComponentPhase;
import com.thewinterframework.component.meta.ComponentDescriptor;
import com.thewinterframework.plugin.WinterPlugin;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Proxy;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.helpers.NOPLogger;

class ComponentAdmissionTest {

    private static @NotNull WinterPlugin plugin() {
        return (WinterPlugin) Proxy.newProxyInstance(
                WinterPlugin.class.getClassLoader(),
                new Class<?>[] {WinterPlugin.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getSLF4JLogger" -> NOPLogger.NOP_LOGGER;
                    case "getBootClass" -> WinterPlugin.class;
                    default -> null;
                });
    }

    @BeforeEach
    void resetDiscoveries() {
        RejectingDecorator.discoveries = 0;
        RejectingDecorator.constructions = 0;
    }

    @Test
    void interceptorCanDiscardComponentBeforeRegistration() throws Exception {
        final var manager = new ComponentManager();
        final var descriptor = ComponentDescriptor.from(InterceptedComponent.class);

        final var registered = manager.registerComponent(
                new ComponentContext(plugin(), descriptor), List.of(new RejectingInterceptor()));

        assertFalse(registered);
        assertEquals(0, manager.components().size());
        assertEquals(0, RejectingDecorator.constructions);
        assertEquals(
                List.of(new SkippedComponent(
                        InterceptedComponent.class.getName(),
                        ComponentPhase.LOAD,
                        "discarded by " + RejectingInterceptor.class.getName())),
                manager.skipped());
    }

    @Test
    void decoratorCanDiscardComponentBeforeDiscovery() throws Exception {
        final var manager = new ComponentManager();
        final var descriptor = ComponentDescriptor.from(DecoratedComponent.class);

        final var registered = manager.registerComponent(new ComponentContext(plugin(), descriptor), List.of());

        assertFalse(registered);
        assertEquals(0, RejectingDecorator.discoveries);
        assertEquals(0, manager.components().size());
        assertNull(manager.getDecorator(RejectingDecorator.class));
    }

    @Test
    void interceptorCanDiscardBeforeInjectionOrEnable() throws Exception {
        final var descriptor = ComponentDescriptor.from(InterceptedComponent.class);
        final var context = new ComponentContext(plugin(), descriptor);
        final var manager = new ComponentManager();
        final ComponentInterceptor rejectInjection = new ComponentInterceptor() {
            @Override
            public @NotNull ComponentDecision decide(
                    final @NotNull ComponentPhase phase, final @NotNull ComponentContext ignored) {
                return phase == ComponentPhase.INJECTION ? ComponentDecision.DISCARD : ComponentDecision.CONTINUE;
            }
        };
        assertFalse(manager.registerComponent(
                context, List.of(rejectInjection), ComponentPhase.LOAD, ComponentPhase.INJECTION));
        assertNull(manager.getDecorator(RejectingDecorator.class));
        assertEquals(0, RejectingDecorator.constructions);

        final ComponentInterceptor rejectEnable = new ComponentInterceptor() {
            @Override
            public @NotNull ComponentDecision decide(
                    final @NotNull ComponentPhase phase, final @NotNull ComponentContext ignored) {
                return phase == ComponentPhase.ENABLE ? ComponentDecision.DISCARD : ComponentDecision.CONTINUE;
            }
        };
        assertFalse(manager.admits(context, List.of(rejectEnable), ComponentPhase.ENABLE));
    }

    private static final class RejectingInterceptor implements ComponentInterceptor {

        @Override
        public @NotNull ComponentDecision decide(final @NotNull ComponentContext context) {
            return ComponentDecision.DISCARD;
        }
    }

    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    @ComponentDecorator(RejectingDecorator.class)
    private @interface Rejected {}

    static final class RejectingDecorator implements ComponentDecoratorHandler<Rejected> {

        private static int discoveries;
        private static int constructions;

        RejectingDecorator() {
            constructions++;
        }

        @Override
        public @NotNull Class<Rejected> getAnnotationType() {
            return Rejected.class;
        }

        @Override
        public @NotNull ComponentDecision decide(final @NotNull ComponentContext context) {
            return ComponentDecision.DISCARD;
        }

        @Override
        public void onDiscoverOnType(final @NotNull Class<?> component, final @NotNull Rejected annotation) {
            discoveries++;
        }
    }

    @Component
    @InterceptedBy(RejectingInterceptor.class)
    @Rejected
    private static final class InterceptedComponent {}

    @Component
    @Rejected
    private static final class DecoratedComponent {}
}
