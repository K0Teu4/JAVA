package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
public interface OrderCheck {
    void check(Order order, OrderCheckChain chain);
}
