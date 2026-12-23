package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Set;

public final class ApiKeyFilter implements Filter {
    private final Set<String> keys;
    public ApiKeyFilter(Set<String> keys) { this.keys = Set.copyOf(keys); }
    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String key = req.getHeader("X-Api-Key");
        if (key == null || !keys.contains(key)) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("text/plain;charset=UTF-8");
            res.getWriter().write("Нужен ключ API");
            return;
        }
        chain.doFilter(request, response);
    }
}
