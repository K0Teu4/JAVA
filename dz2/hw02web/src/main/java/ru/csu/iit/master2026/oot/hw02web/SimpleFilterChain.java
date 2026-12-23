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
