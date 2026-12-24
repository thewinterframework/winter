package com.thewinterframework.processor.wire;

import java.util.Collection;
import org.jetbrains.annotations.NotNull;

public interface ClassListWire {
    @NotNull
    Collection<Class<?>> getWiredClasses();
}
