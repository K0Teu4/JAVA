package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.infra.InMemoryOrderRepository;
final class TestInfrastructure {
    final InMemoryOrderRepository orders = new InMemoryOrderRepository();
    final RecordingNotifier notifier = new RecordingNotifier();
    OrderRepository orders() { return orders; }
    Notifier notifier() { return notifier; }
}
