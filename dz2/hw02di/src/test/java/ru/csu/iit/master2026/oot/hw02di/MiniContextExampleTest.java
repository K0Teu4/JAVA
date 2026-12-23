package ru.csu.iit.master2026.oot.hw02di;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MiniContextExampleTest {

    /** Склад и витрина: витрине нужен склад. */
    record Stock(int items) {
    }

    record Shop(Stock stock) {
    }

    static class ShopConfig {

        @Bean
        Stock stock() {
            return new Stock(5);
        }

        @Bean
        Shop shop(Stock stock) {
            return new Shop(stock);
        }
    }

    @Test
    void витрина_получает_тот_же_склад() {
        MiniContext context = new MiniContext(ShopConfig.class);

        assertThat(context.getBean(Shop.class).stock()).isSameAs(context.getBean(Stock.class));
    }
}
