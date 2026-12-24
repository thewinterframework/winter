package com.thewinterframework.paper.yaml;

import java.lang.annotation.Annotation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record FileNameImpl(@NotNull String value) implements FileName {

    @Override
    public @NotNull Class<? extends Annotation> annotationType() {
        return FileName.class;
    }

    @Override
    public boolean equals(final @Nullable Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FileName)) {
            return false;
        }
        return value.equals(((FileName) o).value());
    }

    @Override
    public int hashCode() {
        // Required by the contract of Annotation.hashCode.
        return 127 * "value".hashCode() ^ value.hashCode();
    }
}
