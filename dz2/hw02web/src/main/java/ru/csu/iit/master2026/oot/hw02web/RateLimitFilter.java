package ru.csu.iit.master2026.oot.hw02web;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class RateLimitFilter implements Filter {
    private final Clock clock;
    private final int perMinute;
    private final Map<String, Window> windows = new HashMap<>();
    private record Window(LocalDateTime minute, int count) { }

    public RateLimitFilter(Clock clock, int perMinute) {
        this.clock = Objects.requireNonNull(clock);
        if (perMinute < 1) throw new IllegalArgumentException("perMinute должен быть не меньше 1");
        this.perMinute = perMinute;
    }

    @Override public synchronized void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String key = req.getHeader("X-Api-Key");
        if (key == null) key = "";
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime minute = now.truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
        Window current = windows.get(key);
        int count = current == null || !current.minute().equals(minute) ? 0 : current.count();
        if (count >= perMinute) {
            LocalDateTime next = minute.plusMinutes(1);
            long millis = Duration.between(now, next).toMillis();
            long seconds = Math.max(0, (millis + 999) / 1000);
            res.setStatus(429);
            res.setHeader("Retry-After", Long.toString(seconds));
            return;
        }
        windows.put(key, new Window(minute, count + 1));
        chain.doFilter(request, response);
    }
}
