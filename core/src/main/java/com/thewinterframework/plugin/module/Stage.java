package com.thewinterframework.plugin.module;

/** Lifecycle stages of a {@link PluginModule}; conditions are evaluated at LOAD and ENABLE. */
public enum Stage {
    LOAD,
    ENABLE,
    DISABLE
}
