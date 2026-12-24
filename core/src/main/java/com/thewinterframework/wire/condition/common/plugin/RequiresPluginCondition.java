package com.thewinterframework.wire.condition.common.plugin;

import com.thewinterframework.plugin.module.Stage;
import com.thewinterframework.wire.condition.ComponentCondition;
import com.thewinterframework.wire.condition.context.ConditionContext;
import java.lang.annotation.Annotation;
import org.jetbrains.annotations.NotNull;

public class RequiresPluginCondition implements ComponentCondition {
    @Override
    public @NotNull Stage getStage() {
        return Stage.LOAD;
    }

    @Override
    public boolean matches(final @NotNull ConditionContext context, final @NotNull Annotation annotation) {
        final var requires = (RequiresPlugin) annotation;
        final var plugins = context.getPlugin().getPlatformManager();
        if (context.getStage() == Stage.LOAD) {
            return plugins.isPluginInstalled(requires.value());
        }
        if (plugins.isPluginEnabled(requires.value())) {
            return true;
        }
        context.getPlugin()
                .getSLF4JLogger()
                .warn(
                        "Skipping {}: {} is installed but not enabled. Declare it as a dependency that loads before this plugin",
                        context.getComponent().getName(),
                        requires.value());
        return false;
    }

    /** Other plugins are only installed at LOAD; whether they started is known at ENABLE. */
    @Override
    public boolean appliesTo(final @NotNull Stage stage) {
        return stage == Stage.LOAD || stage == Stage.ENABLE;
    }
}
