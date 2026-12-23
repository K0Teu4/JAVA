package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.*;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.InMemoryOrderRepository;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.*;

class NotifierDecoratorsTest {
    private Order order(String customerId) {
        Customer customer = new Customer(new CustomerId(customerId), "Анна",
                new Email("anna@example.ru"), "+79000000001");
        return Order.builder().customer(customer).item("Товар", 1, Money.rubles(100))
                .delivery(new CourierDelivery()).build(new OrderId("ORD-1"));
    }

    @Test void retryingNotifierПовторяетТолькоВременныеОшибки() {
        AtomicInteger calls = new AtomicInteger();
        Notifier flaky = new Notifier() {
            public void orderPlaced(Order order) {
                if (calls.incrementAndGet() < 3) throw new NotificationFailedException("timeout");
            }
            public void orderPaid(Order order) { }
            public void orderShipped(Order order) { }
            public void orderCancelled(Order order, Money refund) { }
        };
        new RetryingNotifier(flaky, 3).orderPlaced(order("c-1"));
        assertThat(calls).hasValue(3);
        assertThatThrownBy(() -> new RetryingNotifier(flaky, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test void throttlingNotifierОграничиваетКлиентаИВсегдаУчитываетОтмену() {
        RecordingNotifier recording = new RecordingNotifier();
        ThrottlingNotifier throttled = new ThrottlingNotifier(recording, TestClocks.DEC_10, 2);
        Order firstCustomer = order("c-1");
        throttled.orderPlaced(firstCustomer);
        throttled.orderCancelled(firstCustomer, Money.ZERO);
        throttled.orderPaid(firstCustomer);
        throttled.orderShipped(firstCustomer);

        Order secondCustomer = order("c-2");
        throttled.orderPlaced(secondCustomer);

        assertThat(throttled.dropped()).isEqualTo(2);
        assertThat(recording.events).containsExactly("placed ORD-1", "cancelled ORD-1 refund 0.00 руб.",
                "placed ORD-1");
    }

    @Test void неудачнаяОтправкаНеУчитываетсяВЛимите() {
        AtomicInteger delivered = new AtomicInteger();
        Notifier inner = new Notifier() {
            public void orderPlaced(Order order) { throw new NotificationFailedException("temporary"); }
            public void orderPaid(Order order) { delivered.incrementAndGet(); }
            public void orderShipped(Order order) { delivered.incrementAndGet(); }
            public void orderCancelled(Order order, Money refund) { delivered.incrementAndGet(); }
        };
        ThrottlingNotifier throttled = new ThrottlingNotifier(inner, TestClocks.DEC_10, 1);
        Order order = order("c-1");

        assertThatThrownBy(() -> throttled.orderPlaced(order))
                .isInstanceOf(NotificationFailedException.class);
        throttled.orderPaid(order);
        throttled.orderShipped(order);

        assertThat(delivered).hasValue(1);
        assertThat(throttled.dropped()).isEqualTo(1);
    }

    @Test void trustedCustomerПропускаетПроверкуЛимита() {
        Customer trusted = new Customer(new CustomerId("c-1"), "Анна",
                new Email("anna@example.ru"), "+79000000001");
        Customer other = new Customer(new CustomerId("c-2"), "Борис",
                new Email("boris@example.ru"), "+79000000002");
        var orders = new InMemoryOrderRepository();
        RecordingNotifier notifier = new RecordingNotifier();
        var checks = java.util.List.<OrderCheck>of(
                new PromoValidCheck(TestClocks.DEC_10),
                new TrustedCustomerCheck(Set.of(trusted.id())),
                new MaxTotalCheck(Money.rubles(50_000)));
        PlaceOrder place = new PlaceOrder(orders, notifier, checks);
        Order accepted = place.place(Order.builder().customer(trusted)
                .item("Ноутбук", 1, Money.rubles(64_990)).delivery(new ExpressDelivery()));
        assertThat(accepted.total()).isGreaterThan(Money.rubles(50_000));
        assertThatThrownBy(() -> place.place(Order.builder().customer(other)
                .item("Ноутбук", 1, Money.rubles(64_990)).delivery(new ExpressDelivery())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("больше лимита");
        assertThat(orders.findAll()).hasSize(1);
    }

    @Test void payOrderПубликуетСобытиеЧерезПорт() {
        var orders = new InMemoryOrderRepository();
        Order order = order("c-1");
        orders.save(order);
        java.util.List<OrderEvent> events = new java.util.ArrayList<>();
        new PayOrder(orders, events::add).pay(order.id(), order.total());
        assertThat(events).containsExactly(new OrderPaid(order));
    }
}
