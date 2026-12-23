from pathlib import Path
import textwrap

ROOT = Path("dz2")
JAVA = ROOT / "hw02OrderFlow/src/main/java/ru/csu/iit/master2026/oot/hw02orderflow"
APP = JAVA / "app"
INFRA = JAVA / "infra"
WEB = ROOT / "hw02web/src/main/java/ru/csu/iit/master2026/oot/hw02web"
LEGACY = ROOT / "hw02legacy/src/main/java/ru/csu/iit/master2026/oot/hw02legacy"
LEGACY_TEST = ROOT / "hw02legacy/src/test/java/ru/csu/iit/master2026/oot/hw02legacy"

def write(base, relative, source):
    path = base / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(textwrap.dedent(source).lstrip(), encoding="utf-8")

def remove(path):
    p = ROOT / path
    if p.exists():
        p.unlink()

# Parent POM: the four homework modules inherit from this project.
write(ROOT, "pom.xml", """\
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
  <groupId>com.github.Alexandr-Dolgov</groupId>
  <artifactId>csu-iit-masters-oot-2026</artifactId>
  <version>1.0-SNAPSHOT</version>
  <packaging>pom</packaging>
  <properties>
    <maven.compiler.release>21</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <modules>
    <module>hw02OrderFlow</module>
    <module>hw02web</module>
    <module>hw02legacy</module>
    <module>hw02di</module>
  </modules>
  <build><plugins><plugin>
    <groupId>org.apache.maven.plugins</groupId><artifactId>maven-surefire-plugin</artifactId><version>3.5.2</version>
  </plugin></plugins></build>
</project>
""")

# Task 1. SMS adapter and retry decorator.
write(APP, "NotificationFailedException.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;

public class NotificationFailedException extends RuntimeException {
    public NotificationFailedException(String message) { super(message); }
    public NotificationFailedException(String message, Throwable cause) { super(message, cause); }
}
""")
write(INFRA, "SmsNotifier.java", """\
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
""")
write(APP, "RetryingNotifier.java", """\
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
""")

# Task 3. Application event port, Spring adapter and subscriber.
write(APP, "OrderEvent.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
public interface OrderEvent { }
""")
write(APP, "OrderPaid.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
public record OrderPaid(Order order) implements OrderEvent { }
""")
write(APP, "OrderEvents.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
public interface OrderEvents {
    void publish(OrderEvent event);
}
""")
write(INFRA, "SpringOrderEvents.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.infra;
import org.springframework.context.ApplicationEventPublisher;
import ru.csu.iit.master2026.oot.hw02orderflow.app.OrderEvent;
import ru.csu.iit.master2026.oot.hw02orderflow.app.OrderEvents;
import java.util.Objects;

public final class SpringOrderEvents implements OrderEvents {
    private final ApplicationEventPublisher publisher;
    public SpringOrderEvents(ApplicationEventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher);
    }
    @Override public void publish(OrderEvent event) { publisher.publishEvent(event); }
}
""")
write(INFRA, "OrderPaidNotifier.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.infra;
import org.springframework.context.event.EventListener;
import ru.csu.iit.master2026.oot.hw02orderflow.app.Notifier;
import ru.csu.iit.master2026.oot.hw02orderflow.app.OrderPaid;
import java.util.Objects;

public final class OrderPaidNotifier {
    private final Notifier notifier;
    public OrderPaidNotifier(Notifier notifier) { this.notifier = Objects.requireNonNull(notifier); }
    @EventListener public void onOrderPaid(OrderPaid event) { notifier.orderPaid(event.order()); }
}
""")
write(APP, "PayOrder.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.OrderId;
import java.util.Objects;

/** Сценарий публикует факт оплаты, не зная конкретных подписчиков. */
public final class PayOrder {
    private final OrderRepository orders;
    private final OrderEvents events;

    public PayOrder(OrderRepository orders, OrderEvents events) {
        this.orders = Objects.requireNonNull(orders);
        this.events = Objects.requireNonNull(events);
    }

    /** Совместимость с ранними тестами; основной контракт использует порт OrderEvents. */
    public PayOrder(OrderRepository orders, Notifier notifier) {
        this(orders, event -> {
            if (event instanceof OrderPaid paid) notifier.orderPaid(paid.order());
        });
    }

    public void pay(OrderId id, Money amount) {
        Order order = orders.find(id)
                .orElseThrow(() -> new IllegalArgumentException("Заказ не найден " + id));
        if (!amount.equals(order.total())) {
            throw new IllegalArgumentException("Оплата " + amount + " не совпадает с суммой заказа " + order.total());
        }
        order.pay();
        orders.save(order);
        events.publish(new OrderPaid(order));
    }
}
""")

# Task 5B. Order validation chain and task 5A throttling decorator.
write(APP, "OrderCheck.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
public interface OrderCheck {
    void check(Order order, OrderCheckChain chain);
}
""")
write(APP, "OrderCheckChain.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
@FunctionalInterface
public interface OrderCheckChain {
    void proceed(Order order);
}
""")
write(APP, "PromoValidCheck.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
public final class PromoValidCheck implements OrderCheck {
    private final Clock clock;
    public PromoValidCheck(Clock clock) { this.clock = Objects.requireNonNull(clock); }
    @Override public void check(Order order, OrderCheckChain chain) {
        if (!order.promo().validOn(LocalDate.now(clock))) {
            throw new IllegalArgumentException("Промокод " + order.promo() + " истёк");
        }
        chain.proceed(order);
    }
}
""")
write(APP, "TrustedCustomerCheck.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.CustomerId;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.util.Set;
public final class TrustedCustomerCheck implements OrderCheck {
    private final Set<CustomerId> trusted;
    public TrustedCustomerCheck(Set<CustomerId> trusted) { this.trusted = Set.copyOf(trusted); }
    @Override public void check(Order order, OrderCheckChain chain) {
        if (!trusted.contains(order.customer().id())) chain.proceed(order);
    }
}
""")
write(APP, "MaxTotalCheck.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Money;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.util.Objects;
public final class MaxTotalCheck implements OrderCheck {
    private final Money max;
    public MaxTotalCheck(Money max) { this.max = Objects.requireNonNull(max); }
    @Override public void check(Order order, OrderCheckChain chain) {
        if (order.total().compareTo(max) > 0) {
            throw new IllegalArgumentException("Сумма " + order.total() + " больше лимита " + max);
        }
        chain.proceed(order);
    }
}
""")
write(APP, "PlaceOrder.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/** Создаёт заказ и передаёт его через последовательность проверок. */
public final class PlaceOrder {
    private final OrderRepository orders;
    private final Notifier notifier;
    private final List<OrderCheck> checks;

    public PlaceOrder(OrderRepository orders, Notifier notifier, List<OrderCheck> checks) {
        this.orders = Objects.requireNonNull(orders);
        this.notifier = Objects.requireNonNull(notifier);
        this.checks = List.copyOf(checks);
    }

    public PlaceOrder(OrderRepository orders, Notifier notifier, Clock clock) {
        this(orders, notifier, List.of(new PromoValidCheck(clock)));
    }

    public Order place(Order.Builder draft) {
        Order order = draft.build(orders.nextId());
        proceed(0, order);
        orders.save(order);
        notifier.orderPlaced(order);
        return order;
    }

    private void proceed(int index, Order order) {
        if (index >= checks.size()) return;
        OrderCheck current = checks.get(index);
        current.check(order, next -> proceed(index + 1, next));
    }
}
""")
write(APP, "ThrottlingNotifier.java", """\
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
""")

# Task 2. Spring composition root. All application services are ordinary Java objects.
write(INFRA, "OrderFlowConfig.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.infra;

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
""")
write(APP, "Main.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;

import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.*;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.OrderFlowConfig;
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
""")
remove("hw02OrderFlow/src/main/java/ru/csu/iit/master2026/oot/hw02orderflow/app/Infrastructure.java")
remove("hw02OrderFlow/src/main/java/ru/csu/iit/master2026/oot/hw02orderflow/infra/ConsoleInfrastructure.java")
remove("hw02OrderFlow/src/test/java/ru/csu/iit/master2026/oot/hw02orderflow/infra/ConsoleInfrastructureTest.java")

# Adapt the starter's test fixture to the new composition root.
write(ROOT, "hw02OrderFlow/src/test/java/ru/csu/iit/master2026/oot/hw02orderflow/app/TestInfrastructure.java", """\
package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.InMemoryOrderRepository;
final class TestInfrastructure {
    final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    final RecordingNotifier notifier = new RecordingNotifier();
    OrderRepository orders() { return orders; }
    Notifier notifier() { return notifier; }
}
""")

# Task 4. Servlet filters and a one-request chain.
write(WEB, "RequestIdFilter.java", """\
package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Objects;
import java.util.function.Supplier;

public final class RequestIdFilter implements Filter {
    private final Supplier<String> ids;
    public RequestIdFilter(Supplier<String> ids) { this.ids = Objects.requireNonNull(ids); }
    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String id = req.getHeader("X-Request-Id");
        if (id == null) id = ids.get();
        req.setAttribute("requestId", id);
        res.setHeader("X-Request-Id", id);
        chain.doFilter(request, response);
    }
}
""")
write(WEB, "ApiKeyFilter.java", """\
package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Set;

public final class ApiKeyFilter implements Filter {
    private final Set<String> keys;
    public ApiKeyFilter(Set<String> keys) { this.keys = Set.copyOf(keys); }
    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String key = req.getHeader("X-Api-Key");
        if (key == null || !keys.contains(key)) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("text/plain;charset=UTF-8");
            res.getWriter().write("Нужен ключ API");
            return;
        }
        chain.doFilter(request, response);
    }
}
""")
write(WEB, "RateLimitFilter.java", """\
package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class RateLimitFilter implements Filter {
    private final Clock clock;
    private final int perMinute;
    private final Map<String, Window> windows = new HashMap<>();
    private record Window(LocalDateTime minute, int count) { }

    public RateLimitFilter(Clock clock, int perMinute) {
        this.clock = Objects.requireNonNull(clock);
        if (perMinute < 1) throw new IllegalArgumentException("perMinute должен быть не меньше 1");
        this.perMinute = perMinute;
    }

    @Override public synchronized void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String key = req.getHeader("X-Api-Key");
        if (key == null) key = "";
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime minute = now.truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
        Window current = windows.get(key);
        int count = current == null || !current.minute().equals(minute) ? 0 : current.count();
        if (count >= perMinute) {
            LocalDateTime next = minute.plusMinutes(1);
            long millis = Duration.between(now, next).toMillis();
            long seconds = Math.max(0, (millis + 999) / 1000);
            res.setStatus(429);
            res.setHeader("Retry-After", Long.toString(seconds));
            return;
        }
        windows.put(key, new Window(minute, count + 1));
        chain.doFilter(request, response);
    }
}
""")
write(WEB, "AccessLogFilter.java", """\
package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.function.Consumer;

public final class AccessLogFilter implements Filter {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Clock clock;
    private final Consumer<String> log;
    public AccessLogFilter(Clock clock, Consumer<String> log) {
        this.clock = Objects.requireNonNull(clock);
        this.log = Objects.requireNonNull(log);
    }
    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException ex) {
            res.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            throw ex;
        } finally {
            Object value = req.getAttribute("requestId");
            String requestId = value == null ? "-" : value.toString();
            String time = TIME.format(java.time.LocalTime.now(clock));
            log.accept("%s %s %s %d %s".formatted(
                    time, req.getMethod(), req.getRequestURI(), res.getStatus(), requestId));
        }
    }
}
""")
write(WEB, "SimpleFilterChain.java", """\
package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

public final class SimpleFilterChain implements FilterChain {
    private final List<Filter> filters;
    private final Servlet servlet;
    private int next;
    private boolean servletInvoked;

    public SimpleFilterChain(List<Filter> filters, Servlet servlet) {
        this.filters = List.copyOf(filters);
        this.servlet = Objects.requireNonNull(servlet);
    }

    @Override public void doFilter(ServletRequest request, ServletResponse response)
            throws IOException, ServletException {
        if (servletInvoked) throw new IllegalStateException("Цепочка уже довела запрос до сервлета");
        if (next < filters.size()) {
            Filter filter = filters.get(next++);
            filter.doFilter(request, response, this);
        } else {
            servletInvoked = true;
            servlet.service(request, response);
        }
    }
}
""")

# Task 6. Constructor injection creates seams around time, storage and mail.
write(LEGACY, "RentalSource.java", """\
package ru.csu.iit.master2026.oot.hw02legacy;
import java.util.List;
@FunctionalInterface
public interface RentalSource { List<Rental> findActive(); }
""")
write(LEGACY, "Mailer.java", """\
package ru.csu.iit.master2026.oot.hw02legacy;
@FunctionalInterface
public interface Mailer { void send(String to, String text); }
""")
write(LEGACY, "ReturnReminder.java", """\
package ru.csu.iit.master2026.oot.hw02legacy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** Напоминания о возврате: завтра, сегодня и при просрочке; штраф ограничен залогом. */
public class ReturnReminder {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private final Clock clock;
    private final RentalSource rentals;
    private final Mailer mailer;

    public ReturnReminder() {
        this(Clock.systemDefaultZone(), RentalDatabase.getInstance()::findActive,
                new SmtpMailer("smtp.rental.example", 25)::send);
    }

    public ReturnReminder(Clock clock, RentalSource rentals, Mailer mailer) {
        this.clock = Objects.requireNonNull(clock);
        this.rentals = Objects.requireNonNull(rentals);
        this.mailer = Objects.requireNonNull(mailer);
    }

    public int run() {
        LocalDate today = LocalDate.now(clock);
        int sent = 0;
        for (Rental rental : rentals.findActive()) {
            long overdue = ChronoUnit.DAYS.between(rental.due(), today);
            String text;
            if (overdue == -1) {
                text = "Завтра последний день: верните «" + rental.item() + "» до " + rental.due().format(DATE) + ".";
            } else if (overdue == 0) {
                text = "Сегодня последний день: верните «" + rental.item() + "».";
            } else if (overdue > 0) {
                long fine = Math.min(rental.dailyFineKopecks() * overdue, rental.depositKopecks());
                text = "Просрочка " + overdue + " дн. по «" + rental.item() + "»: штраф "
                        + "%d.%02d руб.".formatted(fine / 100, fine % 100);
                if (fine == rental.depositKopecks()) text += " Залог удержан полностью.";
            } else {
                continue;
            }
            mailer.send(rental.email(), text);
            sent++;
        }
        return sent;
    }
}
""")

# JUnit 5 custom annotation/extension; the method annotation overrides the class annotation.
write(LEGACY_TEST, "FixedClock.java", """\
package ru.csu.iit.master2026.oot.hw02legacy;
import org.junit.jupiter.api.extension.ExtendWith;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@ExtendWith(FixedClockExtension.class)
public @interface FixedClock { String value(); }
""")
write(LEGACY_TEST, "FixedClockExtension.java", """\
package ru.csu.iit.master2026.oot.hw02legacy;
import org.junit.jupiter.api.extension.*;
import java.lang.reflect.AnnotatedElement;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

public final class FixedClockExtension implements ParameterResolver {
    @Override public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == Clock.class;
    }
    @Override public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        Optional<FixedClock> annotation = context.getTestMethod()
                .map(method -> method.getAnnotation(FixedClock.class));
        if (annotation.isEmpty()) {
            annotation = context.getTestClass().map(type -> type.getAnnotation(FixedClock.class));
        }
        FixedClock fixed = annotation.orElseThrow(() ->
                new ParameterResolutionException("Для параметра Clock укажите @FixedClock на тесте или классе"));
        try {
            OffsetDateTime dateTime = OffsetDateTime.parse(fixed.value());
            return Clock.fixed(dateTime.toInstant(), dateTime.getOffset());
        } catch (RuntimeException ex) {
            throw new ParameterResolutionException("Некорректное значение @FixedClock: " + fixed.value(), ex);
        }
    }
}
""")
write(LEGACY_TEST, "ReturnReminderTest.java", """\
package ru.csu.iit.master2026.oot.hw02legacy;

import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ReturnReminderTest {
    @Test
    @FixedClock("2026-12-10T10:00:00+05:00")
    void вещь_со_сроком_завтра_одно_напоминание(Clock clock) {
        Rental rental = new Rental("Палатка", "anna@example.ru", LocalDate.of(2026, 12, 11), 15000, 45000);
        List<String> sent = new ArrayList<>();
        RentalSource source = () -> List.of(rental); // stub
        Mailer mailer = (to, text) -> sent.add(to + "|" + text); // spy
        assertThat(new ReturnReminder(clock, source, mailer).run()).isEqualTo(1);
        assertThat(sent).containsExactly("anna@example.ru|Завтра последний день: верните «Палатка» до 11.12.2026.");
    }

    @Test
    @FixedClock("2026-12-10T10:00:00+05:00")
    void просрочка_ограничена_залогом(Clock clock) {
        Rental rental = new Rental("Палатка", "a@b.ru", LocalDate.of(2026, 12, 7), 15000, 45000);
        List<String> sent = new ArrayList<>();
        int count = new ReturnReminder(clock, () -> List.of(rental), (to, text) -> sent.add(text)).run();
        assertThat(count).isEqualTo(1);
        assertThat(sent.getFirst()).isEqualTo("Просрочка 3 дн. по «Палатка»: штраф 450.00 руб. Залог удержан полностью.");
    }

    @Test
    @FixedClock("2026-12-10T10:00:00+05:00")
    void отправка_проверяется_моком(Clock clock) {
        Rental rental = new Rental("Книга", "reader@example.ru", LocalDate.of(2026, 12, 10), 100, 1000);
        Mailer mailer = mock(Mailer.class);
        ReturnReminder reminder = new ReturnReminder(clock, () -> List.of(rental), mailer);
        assertThat(reminder.run()).isEqualTo(1);
        verify(mailer).send("reader@example.ru", "Сегодня последний день: верните «Книга».");
        verifyNoMoreInteractions(mailer);
    }
}
""")


# Focused tests for the newly implemented homework requirements.
write(ROOT, "hw02OrderFlow/src/test/java/ru/csu/iit/master2026/oot/hw02orderflow/app/NotifierDecoratorsTest.java", """\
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

    @Test void throttlingNotifierОграничиваетКлиентаИВсегдаПропускаетОтмену() {
        RecordingNotifier recording = new RecordingNotifier();
        ThrottlingNotifier throttled = new ThrottlingNotifier(recording, TestClocks.DEC_10, 2);
        Order order = order("c-1");
        throttled.orderPlaced(order);
        throttled.orderPaid(order);
        throttled.orderShipped(order);
        throttled.orderCancelled(order, Money.ZERO);
        assertThat(throttled.dropped()).isEqualTo(1);
        assertThat(recording.events).containsExactly("placed ORD-1", "paid ORD-1",
                "cancelled ORD-1 refund 0.00 руб.");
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
""")

write(ROOT, "hw02web/src/test/java/ru/csu/iit/master2026/oot/hw02web/FiltersTest.java", """\
package ru.csu.iit.master2026.oot.hw02web;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.assertj.core.api.Assertions.*;

class FiltersTest {
    private Clock clock() {
        return Clock.fixed(Instant.parse("2026-12-10T05:00:45Z"), ZoneId.of("Asia/Yekaterinburg"));
    }

    @Test void requestIdAccessLogAndRateLimitWorkTogether() throws Exception {
        OrdersServlet servlet = new OrdersServlet(Map.of("ORD-1", "ORD-1 PAID"));
        List<String> logs = new ArrayList<>();
        RateLimitFilter rateLimit = new RateLimitFilter(clock(), 1);
        List<Filter> filters = List.of(new AccessLogFilter(clock(), logs::add),
                new RequestIdFilter(() -> "req-7"), new ApiKeyFilter(Set.of("secret")), rateLimit);

        MockHttpServletRequest first = new MockHttpServletRequest("GET", "/orders/ORD-1");
        first.addHeader("X-Api-Key", "secret");
        MockHttpServletResponse firstResponse = new MockHttpServletResponse();
        new SimpleFilterChain(filters, servlet).doFilter(first, firstResponse);
        assertThat(firstResponse.getStatus()).isEqualTo(200);
        assertThat(firstResponse.getHeader("X-Request-Id")).isEqualTo("req-7");
        assertThat(logs).containsExactly("10:00:45 GET /orders/ORD-1 200 req-7");

        MockHttpServletRequest second = new MockHttpServletRequest("GET", "/orders/ORD-1");
        second.addHeader("X-Api-Key", "secret");
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        new SimpleFilterChain(filters, servlet).doFilter(second, secondResponse);
        assertThat(secondResponse.getStatus()).isEqualTo(429);
        assertThat(secondResponse.getHeader("Retry-After")).isEqualTo("15");
        assertThat(logs.get(1)).isEqualTo("10:00:45 GET /orders/ORD-1 429 req-7");
    }

    @Test void invalidApiKeyStopsTheChain() throws Exception {
        OrdersServlet servlet = new OrdersServlet(Map.of("ORD-1", "ORD-1 PAID"));
        MockHttpServletResponse response = new MockHttpServletResponse();
        new SimpleFilterChain(List.of(new ApiKeyFilter(Set.of("secret"))), servlet)
                .doFilter(new MockHttpServletRequest("GET", "/orders/ORD-1"), response);
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).isEqualTo("Нужен ключ API");
    }

    @Test void simpleChainCannotInvokeServletTwice() throws Exception {
        OrdersServlet servlet = new OrdersServlet(Map.of("ORD-1", "ORD-1 PAID"));
        SimpleFilterChain chain = new SimpleFilterChain(List.of(), servlet);
        chain.doFilter(new MockHttpServletRequest("GET", "/orders/ORD-1"), new MockHttpServletResponse());
        assertThatThrownBy(() -> chain.doFilter(new MockHttpServletRequest("GET", "/orders/ORD-1"),
                new MockHttpServletResponse())).isInstanceOf(IllegalStateException.class);
    }
}
""")

write(ROOT, "README.md", """\
# Домашняя работа 2 — ООП

Решение расположено в папке dz2 репозитория JAVA, рядом с dz1.

Вариант 6: часть А — ThrottlingNotifier, часть Б — цепочка проверок заказа (PromoValidCheck, TrustedCustomerCheck, MaxTotalCheck).

## Состав
- hw02OrderFlow — SMS-адаптер, декоратор повторов, Spring-конфигурация, события оплаты, ограничитель уведомлений и цепочка проверок.
- hw02web — четыре Servlet-фильтра и одноразовая SimpleFilterChain.
- hw02legacy — внедрение зависимостей в ReturnReminder, тестовые двойники и расширение JUnit FixedClock.
- hw02di — исходный каркас необязательного дополнительного задания.

## Проверка
Из корня репозитория:

    mvn -f dz2/pom.xml test

Требуется JDK 21 и Maven. Тесты используют фиксированные часы, не зависят от даты запуска и не обращаются к реальной почте, SMS-шлюзу или базе данных.
""")


write(ROOT, "hw02OrderFlow/src/test/java/ru/csu/iit/master2026/oot/hw02orderflow/app/SmsNotifierTest.java", """\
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
""")
# Keep the assignment statement and variant table alongside the implementation.
print("Prepared dz2 source tree.")
