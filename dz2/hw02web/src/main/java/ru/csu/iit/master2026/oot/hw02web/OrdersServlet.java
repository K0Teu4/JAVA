package ru.csu.iit.master2026.oot.hw02web;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/**
 * Сервлет заказов: {@code GET /orders/ORD-1} — текст заказа, неизвестный заказ — 404.
 * Ничего не знает ни о ключах, ни о лимитах, ни о журнале: это забота фильтров перед ним.
 */
public class OrdersServlet extends HttpServlet {

    private static final String PREFIX = "/orders/";

    private final Map<String, String> orders;

    /** @param orders номер заказа → текст ответа, например {@code ORD-1 → "ORD-1 PAID 3490.00 руб."} */
    public OrdersServlet(Map<String, String> orders) {
        this.orders = Map.copyOf(orders);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String uri = request.getRequestURI();
        String order = uri.startsWith(PREFIX) ? orders.get(uri.substring(PREFIX.length())) : null;
        response.setContentType("text/plain;charset=UTF-8");
        if (order == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().write("Заказ не найден");
            return;
        }
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(order);
    }
}
