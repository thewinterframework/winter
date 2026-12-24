package com.thewinterframework.test.shop;

import com.google.inject.Inject;
import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.plugin.DataFolder;
import com.thewinterframework.service.annotation.lifecycle.OnReload;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;

@Component
public final class FilePrices implements Prices {
    private final @NotNull Path file;
    private int price = 1;

    @Inject
    public FilePrices(final @DataFolder @NotNull Path folder) {
        this.file = folder.resolve("price.txt");
    }

    @OnReload
    public void read() throws IOException {
        price = Integer.parseInt(Files.readString(file));
    }

    @Override
    public int of(final @NotNull String item) {
        return price;
    }
}
