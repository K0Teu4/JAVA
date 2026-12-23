package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.function.Consumer;

public final class AccessLogFilter implements Filter {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final Clock clock;
    private final Consumer<String> log;
    public AccessLogFilter(Clock clock, Consumer<String> log) {
        this.clock = Objects.requireNonNull(clock);
        this.log = Objects.requireNonNull(log);
    }
    @Override public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException ex) {
            res.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            throw ex;
        } finally {
            Object value = req.getAttribute("requestId");
            String requestId = value == null ? "-" : value.toString();
            String time = TIME.format(java.time.LocalTime.now(clock));
            log.accept("%s %s %s %d %s".formatted(
                    time, req.getMethod(), req.getRequestURI(), res.getStatus(), requestId));
        }
    }
}
