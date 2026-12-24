package com.thewinterframework.service.decorator.scheduler;

import com.thewinterframework.service.annotation.scheduler.RepeatingTask;
import com.thewinterframework.service.meta.scheduler.RepeatingTaskMethod;
import com.thewinterframework.service.meta.scheduler.SchedulerMethod;
import com.thewinterframework.utils.reflect.AnnotatedMethodHandle;
import org.jetbrains.annotations.NotNull;

public class RepeatingTaskDecoratorHandler extends SchedulerDecoratorHandler<RepeatingTask> {
    @Override
    protected @NotNull SchedulerMethod map(
            final @NotNull Class<?> service,
            final @NotNull RepeatingTask annotation,
            final @NotNull AnnotatedMethodHandle<RepeatingTask> method) {
        return new RepeatingTaskMethod(
                service, method, annotation.delay(), annotation.every(), annotation.unit(), annotation.async());
    }

    @Override
    public @NotNull Class<RepeatingTask> getAnnotationType() {
        return RepeatingTask.class;
    }
}
