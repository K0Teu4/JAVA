package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/** Создаёт заказ и передаёт его через последовательность проверок. */
public final class PlaceOrder {
    private final OrderRepository orders;
    private final Notifier notifier;
    private final List<OrderCheck> checks;

    public PlaceOrder(OrderRepository orders, Notifier notifier, List<OrderCheck> checks) {
        this.orders = Objects.requireNonNull(orders);
        this.notifier = Objects.requireNonNull(notifier);
        this.checks = List.copyOf(checks);
    }

    public PlaceOrder(OrderRepository orders, Notifier notifier, Clock clock) {
        this(orders, notifier, List.of(new PromoValidCheck(clock)));
    }

    public Order place(Order.Builder draft) {
        Order order = draft.build(orders.nextId());
        proceed(0, order);
        orders.save(order);
        notifier.orderPlaced(order);
        return order;
    }

    private void proceed(int index, Order order) {
        if (index >= checks.size()) return;
        OrderCheck current = checks.get(index);
        current.check(order, next -> proceed(index + 1, next));
    }
}
