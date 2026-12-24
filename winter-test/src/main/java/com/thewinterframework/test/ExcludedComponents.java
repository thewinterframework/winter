package com.thewinterframework.test;

import com.google.auto.service.AutoService;
import com.thewinterframework.component.admission.ComponentDecision;
import com.thewinterframework.component.context.ComponentContext;
import com.thewinterframework.component.interceptor.ComponentInterceptor;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/** Discards the components that a test excludes. */
@ApiStatus.Internal
@AutoService(ComponentInterceptor.class)
public final class ExcludedComponents implements ComponentInterceptor {
    @Override
    public @NotNull ComponentDecision decide(final @NotNull ComponentContext context) {
        return context.plugin() instanceof final TestPlugin plugin && plugin.excludes(context.componentType())
                ? ComponentDecision.DISCARD
                : ComponentDecision.CONTINUE;
    }
}
