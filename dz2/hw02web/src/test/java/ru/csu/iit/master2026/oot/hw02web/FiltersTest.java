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
