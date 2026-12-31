package com.code2job.code2job.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Adds basic security headers and stops one visitor from using up the shared AI limit. */
@Component
public class RequestLimitFilter extends OncePerRequestFilter {

    private record Minute(long number, Map<String, Integer> requests) {
    }

    private final int limit;
    private volatile Minute current = new Minute(0, new ConcurrentHashMap<>());

    public RequestLimitFilter(@Value("${code2job.requests-per-minute}") int limit) {
        this.limit = limit;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Content-Security-Policy",
                "default-src 'self'; img-src 'self' data:; "
                        + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                        + "font-src https://fonts.gstatic.com; frame-ancestors 'none'; base-uri 'self'");

        if (request.getRequestURI().startsWith("/api/") && overLimit(request.getRemoteAddr())) {
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"message\":\"That was a lot of requests. Wait a minute, then try again.\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean overLimit(String visitor) {
        long now = System.currentTimeMillis() / 60_000;
        Minute minute = current;
        if (minute.number() != now) {
            minute = new Minute(now, new ConcurrentHashMap<>());
            current = minute;
        }
        return minute.requests().merge(visitor, 1, Integer::sum) > limit;
    }
}
