package com.thewinterframework.wire.condition.common.expression;

import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.wire.condition.ComponentCondition;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.lang.annotation.Annotation;
import org.jetbrains.annotations.NotNull;

public class RequiresExpressionCondition implements ComponentCondition {
    @Override
    public @NotNull Stage getStage() {
        return Stage.ENABLE;
    }

    @Override
    public boolean matches(final @NotNull ConditionContext context, final @NotNull Annotation rawAnnotation) {
        final var annotation = (RequiresExpr) rawAnnotation;
        final var resolver = context.getPlugin().getExpressionResolver();
        final var expression = annotation.value();

        return Boolean.TRUE.equals(resolver.resolve(expression, Boolean.class));
    }
}
