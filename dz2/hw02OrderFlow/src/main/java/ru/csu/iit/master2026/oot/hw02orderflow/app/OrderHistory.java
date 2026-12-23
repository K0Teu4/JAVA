package ru.csu.iit.master2026.oot.hw02orderflow.app;

import ru.csu.iit.master2026.oot.hw02orderflow.domain.Order;

import java.util.List;

/**
 * Принцип разделения интерфейса: отчётам нужны только прошлые заказы — ни nextId, ни save.
 * Узкий интерфейс вместо обёртки «только для чтения», которая бросала бы исключения (занятие 2).
 */
public interface OrderHistory {

    List<Order> findAll();
}
