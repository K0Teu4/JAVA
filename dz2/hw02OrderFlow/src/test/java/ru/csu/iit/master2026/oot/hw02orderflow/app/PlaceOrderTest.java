package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CourierDelivery;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Customer;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Email;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Promo;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.InMemoryOrderRepository;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

/** PlaceOrder с каждым видом двойника. Настоящих хранилища и почты нет ни в одном тесте. */
class PlaceOrderTest {

    private final Customer anna = new Customer(new CustomerId("c-1"), "Анна",
            new Email("anna@example.ru"), "+79000000001");

    /** Пустышка: заполняет параметр конструктора. Вызов — ошибка теста. */
    static final class DummyNotifier implements Notifier {
        public void orderPlaced(Order order) { throw new AssertionError("пустышку вызвали"); }
        public void orderPaid(Order order) { throw new AssertionError("пустышку вызвали"); }
        public void orderShipped(Order order) { throw new AssertionError("пустышку вызвали"); }
        public void orderCancelled(Order order, Money refund) { throw new AssertionError("пустышку вызвали"); }
    }

    /** Заглушка: на nextId — заготовленный номер; что сохраняли, не запоминает. */
    static final class FixedIdEmptyRepository implements OrderRepository {
        public OrderId nextId() { return new OrderId("ORD-42"); }
        public void save(Order order) { }
        public Optional<Order> find(OrderId id) { return Optional.empty(); }
        public List<Order> findAll() { return List.of(); }
    }

    @Test
    void фейк_хранилища_и_шпион_уведомлений() {
        InMemoryOrderRepository orders = new InMemoryOrderRepository();
        RecordingNotifier notifier = new RecordingNotifier();

        Order order = new PlaceOrder(orders, notifier, TestClocks.DEC_10).place(Order.builder()
                .customer(anna).item("Чайник", 1, rubles(2490)).delivery(new CourierDelivery()));

        assertThat(orders.find(order.id())).contains(order);
        assertThat(notifier.events).containsExactly("placed ORD-1");
    }

    @Test
    void заглушка_выдаёт_номер_заказа() {
        RecordingNotifier notifier = new RecordingNotifier();

        Order order = new PlaceOrder(new FixedIdEmptyRepository(), notifier, TestClocks.DEC_10).place(Order.builder()
                .customer(anna).item("Чайник", 1, rubles(2490)).delivery(new CourierDelivery()));

        assertThat(order.id()).isEqualTo(new OrderId("ORD-42"));
        assertThat(notifier.events).containsExactly("placed ORD-42");
    }

    @Test
    void новогодний_промокод_действует_31_декабря_в_23_59() {
        // Часы остановлены на последней минуте года: тест не зависит от дня запуска
        RecordingNotifier notifier = new RecordingNotifier();

        new PlaceOrder(new InMemoryOrderRepository(), notifier, TestClocks.DEC_31_LAST_MINUTE).place(Order.builder()
                .customer(anna).item("Чайник", 1, rubles(2490)).delivery(new CourierDelivery())
                .promo(Promo.NEWYEAR15));

        assertThat(notifier.events).containsExactly("placed ORD-1");
    }

    @Test
    void t() {
        PlaceOrder placeOrder = new PlaceOrder(new FixedIdEmptyRepository(), new DummyNotifier(), TestClocks.DEC_10);

        assertThatThrownBy(() -> placeOrder.place(Order.builder()
                .customer(anna).delivery(new CourierDelivery())))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Заказ не может быть пустым");
    }
}
