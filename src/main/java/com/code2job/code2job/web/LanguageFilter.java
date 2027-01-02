package com.code2job.code2job.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** /hi/tutor is /tutor in Hindi. The rest of the app only sees /tutor and the attribute "lang". */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class LanguageFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String uri = request.getRequestURI();
        for (Words.Language language : Words.LANGUAGES) {
            String prefix = language.prefix();
            if (!prefix.isEmpty() && (uri.equals(prefix) || uri.startsWith(prefix + "/"))) {
                String rest = uri.length() > prefix.length() + 1 ? uri.substring(prefix.length()) : "/";
                request.setAttribute("lang", language.code());
                chain.doFilter(new HttpServletRequestWrapper(request) {
                    @Override
                    public String getRequestURI() {
                        return rest;
                    }

                    @Override
                    public String getServletPath() {
                        return rest;
                    }

                    @Override
                    public StringBuffer getRequestURL() {
                        return new StringBuffer(super.getRequestURL().toString().replace(uri, rest));
                    }
                }, response);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
