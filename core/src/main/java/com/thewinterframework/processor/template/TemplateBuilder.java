package com.thewinterframework.processor.template;

import com.thewinterframework.processor.context.ProcessorContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.processing.Filer;
import org.jetbrains.annotations.NotNull;

public final class TemplateBuilder {

    private final @NotNull String template;
    private final @NotNull Map<String, String> placeholders = new HashMap<>();
    private final @NotNull Map<String, List<Map<String, String>>> loops = new HashMap<>();
    private final @NotNull List<UnaryOperator<String>> processors = new ArrayList<>();

    private TemplateBuilder(final @NotNull String template) {
        this.template = Objects.requireNonNull(template, "template");
    }

    /** Creates a builder for an in-memory template. */
    public static @NotNull TemplateBuilder fromString(final @NotNull String template) {
        return new TemplateBuilder(template);
    }

    public static @NotNull TemplateBuilder fromResource(final @NotNull String path) {
        try (final var is = TemplateBuilder.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalArgumentException("Template not found: " + path);
            }
            final var content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return new TemplateBuilder(content);
        } catch (final IOException e) {
            throw new UncheckedIOException("Cannot read template: " + path, e);
        }
    }

    public @NotNull TemplateBuilder placeholder(final @NotNull String key, final @NotNull String value) {
        placeholders.put(key, value);
        return this;
    }

    /** Applies a custom transformation after loops and placeholders have been rendered. */
    public @NotNull TemplateBuilder custom(final @NotNull UnaryOperator<String> processor) {
        this.processors.add(processor);
        return this;
    }

    public @NotNull EachBuilder each(final @NotNull String id) {
        return new EachBuilder(this, id);
    }

    public <T> @NotNull TemplateBuilder withEach(
            final @NotNull String id,
            final @NotNull Iterable<T> iterable,
            final @NotNull BiConsumer<EachBuilder, T> action) {
        final var eachBuilder = new EachBuilder(this, id);
        for (final var t : iterable) {
            action.accept(eachBuilder, t);
        }
        return eachBuilder.end();
    }

    public static final class EachBuilder {
        private final @NotNull TemplateBuilder engine;
        private final @NotNull String id;
        private final @NotNull List<Map<String, String>> items = new ArrayList<>();

        private EachBuilder(final @NotNull TemplateBuilder engine, final @NotNull String id) {
            this.engine = engine;
            this.id = id;
        }

        public @NotNull EachBuilder add(final @NotNull Map<String, String> values) {
            items.add(values);
            return this;
        }

        public @NotNull EachBuilder add(final @NotNull String key, final @NotNull String value) {
            final var map = new HashMap<String, String>();
            map.put(key, value);
            items.add(map);
            return this;
        }

        public @NotNull TemplateBuilder end() {
            engine.loops.put(id, items);
            return engine;
        }
    }

    public @NotNull String render() {
        var result = template;
        for (final var entry : loops.entrySet()) {
            result = processLoop(result, entry.getKey(), entry.getValue());
        }

        for (final var entry : placeholders.entrySet()) {
            result = result.replace("<" + entry.getKey() + ">", entry.getValue());
        }

        for (final var processor : processors) {
            result = processor.apply(result);
        }

        return result;
    }

    private @NotNull String processLoop(
            final @NotNull String input, final @NotNull String id, final @NotNull List<Map<String, String>> items) {
        final var pattern = Pattern.compile(
                "<EACH_" + Pattern.quote(id) + ">([\\s\\S]*?)</EACH_" + Pattern.quote(id) + ">", Pattern.MULTILINE);

        final var matcher = pattern.matcher(input);
        final var sb = new StringBuilder();

        while (matcher.find()) {
            final var block = matcher.group(1);
            final var repeated = new StringBuilder();

            for (final var item : items) {
                var processed = block;
                for (final var entry : item.entrySet()) {
                    processed = processed.replace("<" + entry.getKey() + ">", entry.getValue());
                }
                repeated.append(processed);
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(repeated.toString()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    public void write(final @NotNull ProcessorContext ctx, final @NotNull CharSequence name) {
        write(ctx.filer(), name);
    }

    public void write(final @NotNull Filer filer, final @NotNull CharSequence fullyQualifiedName) {
        try {
            final var file = filer.createSourceFile(fullyQualifiedName);
            try (final var writer = file.openWriter()) {
                writer.write(render());
            }
        } catch (final IOException e) {
            throw new UncheckedIOException("Cannot write generated source: " + fullyQualifiedName, e);
        }
    }
}
