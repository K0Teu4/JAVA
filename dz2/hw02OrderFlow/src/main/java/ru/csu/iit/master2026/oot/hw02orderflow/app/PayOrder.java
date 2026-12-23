package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderId;
import java.util.Objects;

/** Сценарий публикует факт оплаты, не зная конкретных подписчиков. */
public final class PayOrder {
    private final OrderRepository orders;
    private final OrderEvents events;

    public PayOrder(OrderRepository orders, OrderEvents events) {
        this.orders = Objects.requireNonNull(orders);
        this.events = Objects.requireNonNull(events);
    }

    public void pay(OrderId id, Money amount) {
        Order order = orders.find(id)
                .orElseThrow(() -> new IllegalArgumentException("Заказ не найден " + id));
        if (!amount.equals(order.total())) {
            throw new IllegalArgumentException("Оплата " + amount + " не совпадает с суммой заказа " + order.total());
        }
        order.pay();
        orders.save(order);
        events.publish(new OrderPaid(order));
    }
}
