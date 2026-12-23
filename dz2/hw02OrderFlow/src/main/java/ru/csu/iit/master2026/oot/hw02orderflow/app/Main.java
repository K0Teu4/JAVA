package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.*;
import ru.csu.iit.master2026.oot.hw02orderflow.config.OrderFlowConfig;
import java.util.List;
import static ru.csu.iit.master2026.oot.hw02orderflow.domain.Money.rubles;

/** Демонстрационный сценарий; состав объектов задаёт Spring-конфигурация. */
public class Main {
    public static void main(String[] args) {
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(OrderFlowConfig.class)) {
            run(context);
        }
    }

    public static void run(ApplicationContext context) {
        PlaceOrder placeOrder = context.getBean(PlaceOrder.class);
        PayOrder payOrder = context.getBean(PayOrder.class);
        ShipOrder shipOrder = context.getBean(ShipOrder.class);
        TextSalesReport report = context.getBean(TextSalesReport.class);
        CsvSalesReport csv = context.getBean(CsvSalesReport.class);

        Customer anna = new Customer(new CustomerId("c-1"), "Анна",
                new Email("anna@example.ru"), "+79000000001");
        Customer boris = new Customer(new CustomerId("c-2"), "Борис",
                new Email("boris@example.ru"), "+79000000002");
        Customer vera = new Customer(new CustomerId("c-3"), "Вера",
                new Email("vera@example.ru"), "+79000000003");
        List<OrderItem> kettleAndMugs = List.of(
                new OrderItem("Чайник", 1, rubles(2490)),
                new OrderItem("Кружка", 2, rubles(350)));

        Order first = placeOrder.place(Order.builder().customer(anna).items(kettleAndMugs)
                .delivery(new CourierDelivery()));
        payOrder.pay(first.id(), rubles(3490));
        shipOrder.ship(first.id());

        Order second = placeOrder.place(Order.builder().customer(boris).items(kettleAndMugs)
                .delivery(new CourierDelivery()).insured());
        payOrder.pay(second.id(), new Money(359_470));

        Order third = placeOrder.place(Order.builder().customer(vera)
                .item("Ноутбук", 1, rubles(64990)).delivery(new ExpressDelivery()).promo(Promo.SAVE10));
        payOrder.pay(third.id(), rubles(58991));
        shipOrder.ship(third.id());

        placeOrder.place(Order.builder().customer(anna).items(kettleAndMugs).delivery(new Pickup()));

        System.out.println(report.render());
        System.out.println();
        System.out.print(csv.render());
    }
}
