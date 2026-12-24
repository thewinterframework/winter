package com.thewinterframework.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.inject.Key;
import com.thewinterframework.component.admission.SkippedComponent;
import com.thewinterframework.component.lifecycle.ComponentPhase;
import com.thewinterframework.test.shop.FilePrices;
import com.thewinterframework.test.shop.HolidayDiscount;
import com.thewinterframework.test.shop.JoinListener;
import com.thewinterframework.test.shop.Prices;
import com.thewinterframework.test.shop.ServerModule;
import com.thewinterframework.test.shop.Shop;
import com.thewinterframework.test.shop.ShopPlugin;
import com.thewinterframework.test.shop.VaultHook;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

class WinterTestTest {

    @Test
    void runsThePluginUntilItIsClosed() {
        final Shop shop;
        final Path folder;
        try (final var test = plugin().start()) {
            shop = test.get(Shop.class);
            folder = test.dataFolder();
            assertTrue(shop.isOpen());
            assertTrue(Files.isDirectory(folder));
            assertNotNull(test.get(JoinListener.class));

            test.scheduler().advance(Duration.ofSeconds(4));
            assertEquals(0, shop.restocks());
            test.scheduler().advance(Duration.ofSeconds(6));
            assertEquals(2, shop.restocks());
        }
        assertFalse(shop.isOpen());
        assertFalse(Files.exists(folder));
    }

    @Test
    void saysWhyEachComponentWasSkipped() {
        final var discount = new SkippedComponent(
                HolidayDiscount.class.getName(), ComponentPhase.ENABLE, "@RequiresExpr(\"1 > 2\") does not match");

        try (final var test = plugin().start()) {
            assertEquals(
                    List.of(
                            new SkippedComponent(
                                    VaultHook.class.getName(),
                                    ComponentPhase.LOAD,
                                    "@RequiresPlugin(\"Vault\") does not match"),
                            discount),
                    test.skipped());
        }
        try (final var test =
                plugin().installed("Vault").without(JoinListener.class).start()) {
            assertNotNull(test.injector().getExistingBinding(Key.get(VaultHook.class)));
            assertEquals(
                    List.of(
                            new SkippedComponent(
                                    JoinListener.class.getName(),
                                    ComponentPhase.LOAD,
                                    "discarded by " + ExcludedComponents.class.getName()),
                            discount),
                    test.skipped());
        }
    }

    @Test
    void replacesBindings() {
        final Prices fixed = item -> 7;

        try (final var test = plugin().bind(Prices.class, fixed).start()) {
            assertEquals(7, test.get(Shop.class).price("bread"));
        }
    }

    @Test
    void reloadsAndReportsAFailedReload() throws Exception {
        try (final var test = plugin().start()) {
            Files.writeString(test.dataFolder().resolve("price.txt"), "3");
            test.reload();
            assertEquals(3, test.get(FilePrices.class).of("bread"));

            Files.writeString(test.dataFolder().resolve("price.txt"), "free");
            assertThrows(IllegalStateException.class, test::reload);
        }
    }

    @Test
    void aFailedStartHasItsCause() {
        final Prices negative = item -> -1;
        final var builder = plugin().bind(Prices.class, negative);

        assertEquals("Negative price", rootCause(assertThrows(IllegalStateException.class, builder::start)));
        assertEquals(
                "No server",
                rootCause(assertThrows(
                        IllegalStateException.class,
                        () -> WinterTest.of(ShopPlugin.class).start())));
    }

    @Test
    void needsABootClass() {
        final var failure = assertThrows(
                IllegalStateException.class, () -> WinterTest.of(String.class).start());

        assertInstanceOf(ClassNotFoundException.class, failure.getCause());
    }

    private static @NotNull WinterTest.Builder plugin() {
        return WinterTest.of(ShopPlugin.class).without(ServerModule.class);
    }

    private static @NotNull String rootCause(final @NotNull Throwable failure) {
        var cause = failure;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }
}
