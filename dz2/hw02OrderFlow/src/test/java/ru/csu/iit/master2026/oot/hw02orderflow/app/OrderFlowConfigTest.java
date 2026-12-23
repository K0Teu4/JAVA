package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.*;
import ru.csu.iit.master2026.oot.hw02orderflow.config.OrderFlowConfig;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

class OrderFlowConfigTest {
    private static final AtomicReference<OrderPaid> RECEIVED = new AtomicReference<>();

    @Configuration
    static class ObserverConfiguration {
        @Bean CapturingListener capturingListener() {
            return new CapturingListener();
        }
    }

    static class CapturingListener {
        @EventListener
        public void onOrderPaid(OrderPaid event) {
            RECEIVED.set(event);
        }
    }

    @Test
    void springCreatesSharedApplicationGraphAndPublishesPaymentEvent() {
        RECEIVED.set(null);
        try (var context = new AnnotationConfigApplicationContext(
                OrderFlowConfig.class, ObserverConfiguration.class)) {
            OrderRepository orders = context.getBean(OrderRepository.class);
            PlaceOrder placeOrder = context.getBean(PlaceOrder.class);
            Customer customer = new Customer(new CustomerId("c-test"), "Тест",
                    new Email("test@example.ru"), "+79000000001");

            Order order = placeOrder.place(Order.builder().customer(customer)
                    .item("Товар", 1, rubles(500)).delivery(new CourierDelivery()));
            context.getBean(PayOrder.class).pay(order.id(), order.total());

            assertThat(context.getBean(Clock.class)).isNotNull();
            assertThat(context.getBean(TextSalesReport.class).render()).contains("Заказов: 1");
            assertThat(context.getBean(CsvSalesReport.class).render()).contains("ORD-1");
            assertThat(orders.find(order.id())).contains(order);
            assertThat(RECEIVED.get()).isNotNull();
            assertThat(RECEIVED.get().order()).isEqualTo(order);
        }
    }
}
