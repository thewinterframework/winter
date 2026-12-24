package com.thewinterframework.component.admission;

import com.thewinterframework.component.lifecycle.ComponentPhase;
import org.jetbrains.annotations.NotNull;

/**
 * A component that does not run, and why.
 *
 * @param type the class name; the class itself may not exist on this server
 * @param phase the phase that skipped it
 * @param reason the condition, interceptor or decorator that skipped it
 */
public record SkippedComponent(
        @NotNull String type,
        @NotNull ComponentPhase phase,
        @NotNull String reason) {}
