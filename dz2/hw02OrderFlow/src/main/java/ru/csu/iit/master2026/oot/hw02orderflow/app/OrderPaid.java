package ru.csu.iit.master2026.oot.hw02orderflow.app;
import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;
public record OrderPaid(Order order) implements OrderEvent { }
