package com.thewinterframework.expression;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.apache.commons.jexl3.introspection.JexlPermissions;
import org.jetbrains.annotations.NotNull;

/**
 * Lets expressions use plugin and library types freely, while JDK types follow JEXL's restricted set. That blocks
 * reflection, processes and class loading, which no annotation expression needs.
 */
final class ExpressionPermissions extends JexlPermissions.Delegate {

    ExpressionPermissions() {
        super(JexlPermissions.RESTRICTED);
    }

    @Override
    public boolean allow(final @NotNull Package pack) {
        return isTrusted(pack.getName()) || super.allow(pack);
    }

    @Override
    public boolean allow(final @NotNull Class<?> type) {
        return isTrusted(type.getName()) || super.allow(type);
    }

    @Override
    public boolean allow(final @NotNull Constructor<?> constructor) {
        return isTrusted(constructor.getDeclaringClass().getName()) || super.allow(constructor);
    }

    @Override
    public boolean allow(final @NotNull Method method) {
        return isTrusted(method.getDeclaringClass().getName()) || super.allow(method);
    }

    @Override
    public boolean allow(final @NotNull Field field) {
        return isTrusted(field.getDeclaringClass().getName()) || super.allow(field);
    }

    /** Configuration values are often durations, which JEXL's restricted set leaves out. */
    private static boolean isTrusted(final @NotNull String name) {
        final var jdk = name.startsWith("java.")
                || name.startsWith("javax.")
                || name.startsWith("jdk.")
                || name.startsWith("sun.")
                || name.startsWith("com.sun.");
        return !jdk || name.equals("java.time") || name.startsWith("java.time.");
    }
}
