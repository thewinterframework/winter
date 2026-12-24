package com.thewinterframework.component.meta;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IndexFileTest {
    private static final @NotNull String ENTRY = "META-INF/winter/test.index";

    @Test
    void readsAJarThatWasRebuiltInTheSameJvm(@TempDir final @NotNull Path folder) throws IOException {
        final var jar = folder.resolve("api.jar");
        final URL index = URI.create("jar:" + jar.toUri() + "!/" + ENTRY).toURL();

        write(jar, "a.First\n\n  a.Second  \n");
        assertEquals(List.of("a.First", "a.Second"), IndexFile.read(index));

        // Fails on Windows if the first read left the jar open.
        Files.delete(jar);
        write(jar, "b.Other\n".repeat(50));
        assertEquals(50, IndexFile.read(index).size());
    }

    private static void write(final @NotNull Path jar, final @NotNull String content) throws IOException {
        try (final var output = new JarOutputStream(Files.newOutputStream(jar))) {
            output.putNextEntry(new JarEntry(ENTRY));
            output.write(content.getBytes(StandardCharsets.UTF_8));
            output.closeEntry();
        }
    }
}
