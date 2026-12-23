package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Ограничивает частоту уведомлений для каждого клиента в скользящем часовом окне. */
public final class ThrottlingNotifier implements Notifier {
    private static final Duration WINDOW = Duration.ofHours(1);
    private final Notifier inner;
    private final Clock clock;
    private final int perHour;
    private final Map<CustomerId, Deque<Instant>> sent = new HashMap<>();
    private int dropped;

    public ThrottlingNotifier(Notifier inner, Clock clock, int perHour) {
        this.inner = Objects.requireNonNull(inner);
        this.clock = Objects.requireNonNull(clock);
        if (perHour < 1) throw new IllegalArgumentException("perHour должен быть не меньше 1");
        this.perHour = perHour;
    }

    public synchronized int dropped() { return dropped; }

    private void dispatch(Order order, boolean always) {
        CustomerId customer = order.customer().id();
        Instant now = clock.instant();
        Deque<Instant> history = sent.computeIfAbsent(customer, ignored -> new ArrayDeque<>());
        Instant cutoff = now.minus(WINDOW);
        while (!history.isEmpty() && !history.peekFirst().isAfter(cutoff)) history.removeFirst();
        if (!always && history.size() >= perHour) {
            dropped++;
            return;
        }
        history.addLast(now);
    }

    @Override public synchronized void orderPlaced(Order order) {
        if (allowed(order, false)) inner.orderPlaced(order);
    }
    @Override public synchronized void orderPaid(Order order) {
        if (allowed(order, false)) inner.orderPaid(order);
    }
    @Override public synchronized void orderShipped(Order order) {
        if (allowed(order, false)) inner.orderShipped(order);
    }
    @Override public synchronized void orderCancelled(Order order, Money refund) {
        allowed(order, true);
        inner.orderCancelled(order, refund);
    }

    private boolean allowed(Order order, boolean always) {
        CustomerId customer = order.customer().id();
        Instant now = clock.instant();
        Deque<Instant> history = sent.computeIfAbsent(customer, ignored -> new ArrayDeque<>());
        Instant cutoff = now.minus(WINDOW);
        while (!history.isEmpty() && !history.peekFirst().isAfter(cutoff)) history.removeFirst();
        if (!always && history.size() >= perHour) {
            dropped++;
            return false;
        }
        history.addLast(now);
        return true;
    }
}
