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
        if (id == null || id.isBlank()) id = ids.get();
        req.setAttribute("requestId", id);
        res.setHeader("X-Request-Id", id);
        chain.doFilter(request, response);
    }
}
