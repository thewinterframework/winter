package com.thewinterframework.component.meta;

import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import org.jetbrains.annotations.NotNull;

/** Reads compile-time main-thread classifications from each plugin class loader. */
public final class SyncLoadingIndex {

    public static final @NotNull String RESOURCE = "META-INF/winter/sync-components.index";
    private static final @NotNull Map<ClassLoader, Set<String>> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private SyncLoadingIndex() {}

    public static boolean contains(final @NotNull Class<?> type) {
        final var loader = type.getClassLoader();
        return loader != null
                && CACHE.computeIfAbsent(loader, SyncLoadingIndex::read).contains(type.getName());
    }

    private static @NotNull Set<String> read(final @NotNull ClassLoader loader) {
        final Set<String> names = new HashSet<>();
        try {
            final var resources = loader.getResources(RESOURCE);
            while (resources.hasMoreElements()) {
                names.addAll(IndexFile.read(resources.nextElement()));
            }
        } catch (final IOException exception) {
            throw new IllegalStateException("Cannot read Winter sync-loading metadata", exception);
        }
        return Set.copyOf(names);
    }
}
