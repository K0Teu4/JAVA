package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.junit.jupiter.api.Test;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.*;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.SmsNotifier;
import ru.csu.iit.master2026.oot.hw02orderflow.vendor.sms.GatewayTimeoutException;
import ru.csu.iit.master2026.oot.hw02orderflow.vendor.sms.SmsGatewayClient;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.*;

class SmsNotifierTest {
    private Order order(String name) {
        Customer customer = new Customer(new CustomerId("c-1"), name,
                new Email("anna@example.ru"), "+79000000001");
        return Order.builder().customer(customer).item("Товар", 1, Money.rubles(100))
                .delivery(new CourierDelivery()).build(new OrderId("ORD-1"));
    }

    @Test void адаптерНормализуетНомерИОбрезаетДлинныйТекст() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try {
            System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
            new SmsNotifier(new SmsGatewayClient(0)).orderPlaced(order("А".repeat(220)));
        } finally {
            System.setOut(original);
        }
        String line = bytes.toString(StandardCharsets.UTF_8).trim();
        assertThat(line).startsWith("[SMS-GW 79000000001] ");
        String body = line.substring(line.indexOf("] ") + 2);
        assertThat(body).hasSize(160).endsWith("...");
    }

    @Test void таймаутШлюзаПреобразуетсяВПовторяемуюОшибку() {
        assertThatThrownBy(() -> new SmsNotifier(new SmsGatewayClient(1)).orderPaid(order("Анна")))
                .isInstanceOf(NotificationFailedException.class)
                .hasCauseInstanceOf(GatewayTimeoutException.class);
    }
}
