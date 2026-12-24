package com.thewinterframework.test.shop;

import com.google.inject.Inject;
import com.thewinterframework.component.annotation.Component;
import com.thewinterframework.service.annotation.lifecycle.OnDisable;
import com.thewinterframework.service.annotation.lifecycle.OnEnable;
import com.thewinterframework.service.annotation.scheduler.RepeatingTask;
import org.jetbrains.annotations.NotNull;

@Component
public final class Shop {
    private final @NotNull Prices prices;
    private boolean open;
    private int restocks;

    @Inject
    public Shop(final @NotNull Prices prices) {
        this.prices = prices;
    }

    @OnEnable
    public void open() {
        if (prices.of("bread") < 0) {
            throw new IllegalArgumentException("Negative price");
        }
        open = true;
    }

    @OnDisable
    public void close() {
        open = false;
    }

    @RepeatingTask(delay = "5", every = "5", unit = "SECONDS")
    public void restock() {
        restocks++;
    }

    public int price(final @NotNull String item) {
        return prices.of(item);
    }

    public boolean isOpen() {
        return open;
    }

    public int restocks() {
        return restocks;
    }
}
