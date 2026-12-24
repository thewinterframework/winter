package com.thewinterframework.module.processor;

import com.thewinterframework.module.PluginComponentModule;
import com.thewinterframework.module.annotation.ModuleComponent;
import com.thewinterframework.plugin.module.PluginModule;
import com.thewinterframework.processor.clazz.ClassWireProcessor;
import com.thewinterframework.processor.context.ProcessorContext;
import com.thewinterframework.utils.reflect.ProcessorUtils;
import java.lang.annotation.Annotation;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.NotNull;

/** Annotation processor for {@link ModuleComponent}. */
public class ModuleComponentAnnotationProcessor extends ClassWireProcessor {

    @Override
    protected @NotNull Class<? extends Annotation> wiredAnnotation() {
        return ModuleComponent.class;
    }

    @Override
    public void onRoundStart(final @NotNull ProcessorContext ctx) {
        ctx.wireModule(PluginComponentModule.class);
    }

    @Override
    protected boolean filter(
            final @NotNull TypeElement annotation,
            final @NotNull Element element,
            final @NotNull ProcessorContext ctx) {
        return ProcessorUtils.isChild(
                element.asType(),
                ProcessorUtils.asElement(env, PluginModule.class).asType());
    }
}
