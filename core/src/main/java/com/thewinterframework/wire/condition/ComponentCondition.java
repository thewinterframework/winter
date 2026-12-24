package com.thewinterframework.wire.condition;

import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.wire.condition.context.ConditionContext;

import org.jetbrains.annotations.NotNull;

import java.lang.annotation.Annotation;

public interface ComponentCondition {

  Stage getStage();

  /**
   * Checks whether the condition is evaluated at a stage. Override it to evaluate the condition at more than one;
   * {@link ConditionContext#getStage()} tells them apart.
   *
   * @param stage the current stage
   * @return whether to evaluate the condition
   */
  default boolean appliesTo(final @NotNull Stage stage) {
    return stage == getStage();
  }

  boolean matches(final ConditionContext context, final Annotation annotation);
}