package com.thewinterframework.paper.yaml;

import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public record YamlConfigExpressionWrapper(@NotNull YamlConfiguration config) {
    public @Nullable Object get(final @NotNull String path) {
        return config.get(path);
    }
}
