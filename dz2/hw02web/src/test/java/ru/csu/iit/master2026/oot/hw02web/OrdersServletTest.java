package ru.csu.iit.master2026.oot.hw02web;

import jakarta.servlet.Filter;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Как тестировать сервлет и фильтры без сервера: запрос и ответ — заготовки из spring-test. */
class OrdersServletTest {

    private final OrdersServlet servlet = new OrdersServlet(Map.of("ORD-1", "ORD-1 PAID 3490.00 руб."));

    @Test
    void известный_заказ() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/orders/ORD-1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        servlet.service(request, response);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).isEqualTo("ORD-1 PAID 3490.00 руб.");
    }

    @Test
    void неизвестный_заказ_404() throws ServletException, IOException {
        MockHttpServletResponse response = new MockHttpServletResponse();

        servlet.service(new MockHttpServletRequest("GET", "/orders/ORD-9"), response);

        assertThat(response.getStatus()).isEqualTo(404);
    }

    @Test
    void MockFilterChain_проводит_запрос_через_фильтры_к_сервлету() throws ServletException, IOException {
        List<String> trace = new ArrayList<>();
        Filter tracing = (request, response, chain) -> {
            trace.add("до");
            chain.doFilter(request, response);
            trace.add("после");
        };
        MockHttpServletResponse response = new MockHttpServletResponse();

        new MockFilterChain(servlet, tracing).doFilter(new MockHttpServletRequest("GET", "/orders/ORD-1"), response);

        assertThat(trace).containsExactly("до", "после");
        assertThat(response.getStatus()).isEqualTo(200);
    }
}
