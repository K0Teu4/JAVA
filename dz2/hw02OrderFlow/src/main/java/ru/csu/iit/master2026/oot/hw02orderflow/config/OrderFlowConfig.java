package ru.csu.iit.master2026.oot.hw02orderflow.config;

import ru.csu.iit.master2026.oot.hw02orderflow.infra.*;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.app.*;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import java.time.Clock;
import java.util.List;
import java.util.Set;

@Configuration
public class OrderFlowConfig {
    @Bean public OrderRepository orders() { return new InMemoryOrderRepository(); }
    @Bean public Clock clock() { return Clock.systemDefaultZone(); }
    @Bean public Notifier notifier(Clock clock) {
        Notifier composite = new CompositeNotifier(new RefundNotifier(), new ConsoleNotifier());
        return new ThrottlingNotifier(composite, clock, 100);
    }
    @Bean public OrderEvents orderEvents(ApplicationEventPublisher publisher) {
        return new SpringOrderEvents(publisher);
    }
    @Bean public OrderPaidNotifier orderPaidNotifier(Notifier notifier) {
        return new OrderPaidNotifier(notifier);
    }
    @Bean @Order(1) public PromoValidCheck promoValidCheck(Clock clock) { return new PromoValidCheck(clock); }
    @Bean @Order(2) public TrustedCustomerCheck trustedCustomerCheck() { return new TrustedCustomerCheck(Set.of()); }
    @Bean @Order(3) public MaxTotalCheck maxTotalCheck() { return new MaxTotalCheck(Money.rubles(1_000_000)); }
    @Bean public PlaceOrder placeOrder(OrderRepository orders, Notifier notifier, List<OrderCheck> checks) {
        return new PlaceOrder(orders, notifier, checks);
    }
    @Bean public PayOrder payOrder(OrderRepository orders, OrderEvents events) { return new PayOrder(orders, events); }
    @Bean public ShipOrder shipOrder(OrderRepository orders, Notifier notifier) { return new ShipOrder(orders, notifier); }
    @Bean public CancelOrder cancelOrder(OrderRepository orders, Notifier notifier) { return new CancelOrder(orders, notifier); }
    @Bean public TextSalesReport textSalesReport(OrderRepository orders) { return new TextSalesReport(orders); }
    @Bean public CsvSalesReport csvSalesReport(OrderRepository orders) { return new CsvSalesReport(orders); }
}
