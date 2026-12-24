package com.thewinterframework.processor.component;

import com.thewinterframework.processor.context.ProcessorContext;
import com.thewinterframework.processor.template.TemplateBuilder;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.StandardLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Publishes the {@code @Expose} contracts of a plugin and generates, in each consumer, the module that binds them to
 * the instance owned by that plugin.
 */
public final class ExposedServicesProcessor {

    public static final @NotNull String INDEX = "META-INF/winter/exposed-services.index";
    private static final @NotNull String MODULE_NAME = "ExposedServicesModule";

    private ExposedServicesProcessor() {}

    /**
     * Returns the name of the generated API method that returns a contract.
     *
     * @param contractSimpleName the simple name of the exposed contract
     * @return the getter name
     */
    public static @NotNull String getterName(final @NotNull String contractSimpleName) {
        return "get" + contractSimpleName;
    }

    /**
     * Writes the index consumers read to find the exposed contracts.
     *
     * @param environment the processing environment
     * @param apiName the qualified name of the generated API interface
     * @param contracts the exposed contracts
     * @throws IOException if the index cannot be written
     */
    public static void writeIndex(
            final @NotNull ProcessingEnvironment environment,
            final @NotNull String apiName,
            final @NotNull Iterable<@NotNull TypeElement> contracts)
            throws IOException {
        final var resource = environment.getFiler().createResource(StandardLocation.CLASS_OUTPUT, "", INDEX);
        try (final var writer = resource.openWriter()) {
            for (final var contract : contracts) {
                writer.write(contract.getQualifiedName() + "=" + apiName + "\n");
            }
        }
    }

    /**
     * Generates and wires the consumer module for every exposed contract on the annotation processor path.
     *
     * @param context the context of the consumer plugin
     * @param boundContracts contracts the consumer already binds to its own {@code @External} implementation
     */
    static void generateConsumerModule(
            final @NotNull ProcessorContext context, final @NotNull Set<@NotNull String> boundContracts) {
        final var ownApi = ((TypeElement) context.getPluginClass()).getQualifiedName() + "API";
        final var contractsByApi = new TreeMap<String, List<Service>>();
        for (final var entry : readIndexes(context).entrySet()) {
            final var contract = entry.getKey();
            final var api = entry.getValue();
            if (api.equals(ownApi) || boundContracts.contains(contract)) {
                continue;
            }
            final var service = resolve(context, contract, api);
            if (service != null) {
                contractsByApi.computeIfAbsent(api, unused -> new ArrayList<>()).add(service);
            }
        }
        if (contractsByApi.isEmpty()) {
            return;
        }

        final var packageName = context.getWinterModulePackageString();
        final var qualifiedName = context.getWinterModuleQualifiedNameStringFor(MODULE_NAME);
        TemplateBuilder.fromResource("generated/ExposedServicesModuleTemplate.java")
                .placeholder("PACKAGE_NAME", packageName)
                .placeholder("CLASS_NAME", MODULE_NAME)
                .placeholder("INSTALLS", renderInstalls(contractsByApi.keySet()))
                .placeholder("PROVIDERS", renderProviders(contractsByApi))
                .write(context, qualifiedName);
        context.wireModule(qualifiedName);
    }

    private static @NotNull Map<String, String> readIndexes(final @NotNull ProcessorContext context) {
        final var services = new TreeMap<String, String>();
        try {
            for (final var resource : ComponentMetadataProcessor.processorPathResources(INDEX)) {
                try (final var reader =
                        new BufferedReader(new InputStreamReader(resource.openStream(), StandardCharsets.UTF_8))) {
                    for (final var line : reader.lines()
                            .map(String::trim)
                            .filter(entry -> !entry.isEmpty())
                            .toList()) {
                        final var separator = line.indexOf('=');
                        if (separator < 1 || separator == line.length() - 1) {
                            throw new IllegalStateException("Malformed Winter exposed service: " + line);
                        }
                        final var contract = line.substring(0, separator);
                        final var api = line.substring(separator + 1);
                        final var previous = services.putIfAbsent(contract, api);
                        if (previous != null && !previous.equals(api)) {
                            context.messager()
                                    .printError(
                                            "Contract " + contract + " is exposed by both " + previous + " and " + api);
                        }
                    }
                }
            }
        } catch (final IOException exception) {
            throw new IllegalStateException("Cannot read Winter exposed service indexes", exception);
        }
        return services;
    }

    /** The processor path can hold transitive APIs the consumer does not compile against; those are skipped. */
    private static @Nullable Service resolve(
            final @NotNull ProcessorContext context, final @NotNull String contract, final @NotNull String api) {
        final var contractElement = context.elements().getTypeElement(contract);
        final var apiElement = context.elements().getTypeElement(api);
        if (contractElement == null || apiElement == null || !isPublic(contractElement)) {
            context.messager()
                    .printNote("Skipping exposed service " + contract
                            + ": it is not public or not on the compile classpath");
            return null;
        }
        final var getter = getterName(contractElement.getSimpleName().toString());
        final var declared = ElementFilter.methodsIn(apiElement.getEnclosedElements()).stream()
                .anyMatch(method -> method.getSimpleName().contentEquals(getter));
        if (!declared) {
            context.messager().printError(api + " does not declare " + getter + "() for " + contract);
            return null;
        }
        return new Service(contract, getter);
    }

    private static boolean isPublic(final @NotNull TypeElement type) {
        for (Element current = type; current instanceof TypeElement; current = current.getEnclosingElement()) {
            final var nestedInInterface =
                    current.getEnclosingElement().getKind().isInterface();
            if (!nestedInInterface && !current.getModifiers().contains(Modifier.PUBLIC)) {
                return false;
            }
        }
        return true;
    }

    private static @NotNull String renderInstalls(final @NotNull Set<String> apis) {
        final var source = new StringBuilder();
        var index = 0;
        for (final var api : apis) {
            source.append("    if (ExposedServices.isAvailable(getClass(), \"")
                    .append(api)
                    .append("\")) {\n")
                    .append("      Services")
                    .append(index++)
                    .append(".bind(binder);\n")
                    .append("    }\n");
        }
        return source.toString();
    }

    /** Each API gets its own nested class, so the types of an absent plugin are never linked. */
    private static @NotNull String renderProviders(final @NotNull Map<String, List<Service>> contractsByApi) {
        final var source = new StringBuilder();
        var index = 0;
        for (final var entry : contractsByApi.entrySet()) {
            source.append("\n  @SuppressWarnings({\"rawtypes\", \"unchecked\"})\n")
                    .append("  private static final class Services")
                    .append(index++)
                    .append(" {\n")
                    .append("    private static void bind(final Binder binder) {\n");
            for (final var service : entry.getValue()) {
                source.append("      binder.bind(")
                        .append(service.contract())
                        .append(".class).toProvider((Provider<")
                        .append(service.contract())
                        .append(">) () ->\n          ")
                        .append(entry.getKey())
                        .append(".Provider.getInstance().")
                        .append(service.getter())
                        .append("());\n");
            }
            source.append("    }\n  }\n");
        }
        return source.toString();
    }

    private record Service(
            @NotNull String contract, @NotNull String getter) {}
}
