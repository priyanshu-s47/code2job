package com.code2job.code2job.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Adds basic security headers and stops one visitor from using up the shared AI limit. */
@Component
public class RequestLimitFilter extends OncePerRequestFilter {

    private record Minute(long number, Map<String, Integer> requests) {
    }

    private final int limit;
    private final String compiler;
    private volatile Minute current = new Minute(0, new ConcurrentHashMap<>());

    public RequestLimitFilter(@Value("${code2job.requests-per-minute}") int limit,
                              @Value("${code2job.runner-url}") String runnerUrl) {
        this.limit = limit;
        URI runner = URI.create(runnerUrl);
        this.compiler = runner.getScheme() + "://" + runner.getAuthority();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Content-Security-Policy", policyFor(request.getRequestURI()));

        if (request.getRequestURI().startsWith("/api/") && overLimit(request.getRemoteAddr(), request.getRequestURI())) {
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"message\":\"That was a lot of requests. Wait a minute, then try again.\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * Visitors' own programs run only in files under /runner, each with its own rules. Those files may run
     * typed code, but cannot reach our pages, our API or the visitor's saved drafts.
     */
    private String policyFor(String path) {
        if (path.matches("/runner/page(-\\w+)?\\.html")) {
            return "sandbox allow-scripts; default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline' https:; "
                    + "img-src data: https:; font-src https:; frame-ancestors 'self'";
        }
        if (path.startsWith("/runner/")) {
            return "default-src 'none'; script-src 'self' 'unsafe-eval' https://cdn.jsdelivr.net; connect-src https://cdn.jsdelivr.net";
        }
        return "default-src 'self'; connect-src 'self' " + compiler + "; img-src 'self' data:; "
                + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                + "font-src 'self' https://fonts.gstatic.com; object-src 'none'; frame-ancestors 'none'; base-uri 'self'";
    }

    /** Running code and making a PDF cost us no AI, and someone who practises does it often, so they count apart. */
    private boolean overLimit(String visitor, String path) {
        boolean light = path.equals("/api/run") || path.equals("/api/known") || path.equals("/api/resume/pdf") || path.equals("/api/resume/docx");
        long now = System.currentTimeMillis() / 60_000;
        Minute minute = current;
        if (minute.number() != now) {
            minute = new Minute(now, new ConcurrentHashMap<>());
            current = minute;
        }
        return minute.requests().merge(light ? visitor + " light" : visitor, 1, Integer::sum) > (light ? limit * 4 : limit);
    }
}
