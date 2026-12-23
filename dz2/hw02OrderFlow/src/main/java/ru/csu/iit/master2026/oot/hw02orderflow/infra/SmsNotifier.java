package ru.csu.iit.master2026.oot.hw02orderflow.infra;

import ru.csu.iit.master2026.oot.hw02orderflow.app.NotificationFailedException;
import ru.csu.iit.master2026.oot.hw02orderflow.app.Notifier;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.vendor.sms.GatewayTimeoutException;
import ru.csu.iit.master2026.oot.hw02orderflow.vendor.sms.SmsGatewayClient;
import ru.csu.iit.master2026.oot.hw02orderflow.vendor.sms.SmsMessage;

public final class SmsNotifier implements Notifier {
    private final SmsGatewayClient gateway;

    public SmsNotifier(SmsGatewayClient gateway) {
        this.gateway = java.util.Objects.requireNonNull(gateway);
    }

    private void send(Order order, String text) {
        String phone = order.customer().phone();
        if (phone.startsWith("+")) phone = phone.substring(1);
        if (text.length() > SmsMessage.MAX_LENGTH) {
            text = text.substring(0, SmsMessage.MAX_LENGTH - 3) + "...";
        }
        try {
            gateway.submit(new SmsMessage(phone, text));
        } catch (GatewayTimeoutException ex) {
            throw new NotificationFailedException("Не удалось отправить SMS", ex);
        }
    }

    @Override public void orderPlaced(Order order) {
        send(order, order.customer().name() + ", заказ " + order.id() + " принят. Сумма: " + order.total());
    }
    @Override public void orderPaid(Order order) {
        send(order, "Заказ " + order.id() + " оплачен");
    }
    @Override public void orderShipped(Order order) {
        send(order, "Заказ " + order.id() + " передан в доставку, срок " + order.delivery().days() + " дн.");
    }
    @Override public void orderCancelled(Order order, Money refund) {
        send(order, "Заказ " + order.id() + " отменён");
    }
}
