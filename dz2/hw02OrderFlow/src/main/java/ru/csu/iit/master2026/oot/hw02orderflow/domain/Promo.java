package ru.csu.iit.master2026.oot.hw02orderflow.domain;

import java.time.LocalDate;

/** Промокод маркетинга. Действует только на товары, не на доставку и страховку. */
public enum Promo {

    NONE {
        @Override
        public Money apply(Money goods) {
            return goods;
        }
    },

    /** Скидка 10% на товары. */
    SAVE10 {
        @Override
        public Money apply(Money goods) {
            return goods.minus(goods.percent(10));
        }
    },

    /** Минус 500 руб. на товары от 3000 руб. */
    SAVE500 {
        @Override
        public Money apply(Money goods) {
            return goods.isAtLeast(Money.rubles(3000)) ? goods.minus(Money.rubles(500)) : goods;
        }
    },

    /** Новогодняя скидка 15% на товары. Действует по 31 декабря 2026 включительно. */
    NEWYEAR15 {
        @Override
        public Money apply(Money goods) {
            return goods.minus(goods.percent(15));
        }

        @Override
        public boolean validOn(LocalDate date) {
            return !date.isAfter(LocalDate.of(2026, 12, 31));
        }
    };

    public abstract Money apply(Money goods);

    /** Действует ли промокод в этот день. Большинство — бессрочные. */
    public boolean validOn(LocalDate date) {
        return true;
    }
}
