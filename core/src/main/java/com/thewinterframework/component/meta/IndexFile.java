package com.thewinterframework.component.meta;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/** Reads the index files that Winter generates into jars. */
@ApiStatus.Internal
public final class IndexFile {
    private IndexFile() {}

    /**
     * Reads the entries of an index.
     *
     * @param index the location of the file
     * @return the lines with content, trimmed
     * @throws IOException if the file cannot be read
     */
    public static @NotNull List<@NotNull String> read(final @NotNull URL index) throws IOException {
        final var connection = index.openConnection();
        // The JVM would keep the jar open, and a build daemon would then read the old jar after it is rebuilt.
        connection.setUseCaches(false);
        try (final var reader =
                new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .toList();
        }
    }
}
