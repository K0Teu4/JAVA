package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CourierDelivery;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Customer;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Email;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderId;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

/** Те же тесты PlaceOrder на Mockito: двойники без единого самописного класса. */
class PlaceOrderMockitoTest {

    private final Customer anna = new Customer(new CustomerId("c-1"), "Анна",
            new Email("anna@example.ru"), "+79000000001");

    private final OrderRepository orders = mock(OrderRepository.class);
    private final Notifier notifier = mock(Notifier.class);
    private final PlaceOrder placeOrder = new PlaceOrder(orders, notifier, TestClocks.DEC_10);

    @Test
    void заказ_сохранён_и_клиент_уведомлён() {
        when(orders.nextId()).thenReturn(new OrderId("ORD-42"));

        Order order = placeOrder.place(Order.builder()
                .customer(anna).item("Чайник", 1, rubles(2490)).delivery(new CourierDelivery()));

        verify(orders).save(order);
        verify(notifier).orderPlaced(order);
        verifyNoMoreInteractions(notifier);
    }

    @Test
    void пустой_заказ_не_сохранён_и_уведомлений_нет() {
        when(orders.nextId()).thenReturn(new OrderId("ORD-42"));

        assertThatThrownBy(() -> placeOrder.place(Order.builder()
                .customer(anna).delivery(new CourierDelivery())))
                .isInstanceOf(IllegalArgumentException.class);

        verify(orders, never()).save(any());
        verifyNoInteractions(notifier);
    }
}
