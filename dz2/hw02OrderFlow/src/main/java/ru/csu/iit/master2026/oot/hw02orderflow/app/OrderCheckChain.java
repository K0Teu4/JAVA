package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
@FunctionalInterface
public interface OrderCheckChain {
    void proceed(Order order);
}
