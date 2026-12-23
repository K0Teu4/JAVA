package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.util.Objects;

public final class RetryingNotifier implements Notifier {
    private final Notifier inner;
    private final int maxAttempts;

    public RetryingNotifier(Notifier inner, int maxAttempts) {
        this.inner = Objects.requireNonNull(inner);
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts должен быть не меньше 1");
        this.maxAttempts = maxAttempts;
    }

    @FunctionalInterface private interface Call { void run(); }
    private void retry(Call call) {
        for (int attempt = 1; ; attempt++) {
            try { call.run(); return; }
            catch (NotificationFailedException ex) {
                if (attempt >= maxAttempts) throw ex;
            }
        }
    }

    @Override public void orderPlaced(Order order) { retry(() -> inner.orderPlaced(order)); }
    @Override public void orderPaid(Order order) { retry(() -> inner.orderPaid(order)); }
    @Override public void orderShipped(Order order) { retry(() -> inner.orderShipped(order)); }
    @Override public void orderCancelled(Order order, Money refund) { retry(() -> inner.orderCancelled(order, refund)); }
}
