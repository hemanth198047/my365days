package com.my365days.core;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Per-address limit on the requests where a password or code could be guessed, or mail sent. In memory: move to a shared store before running several instances. */
@Component
public class RateLimit extends OncePerRequestFilter {
    private static final int PER_MINUTE = 20;
    private static final Set<String> GUARDED = Set.of("/api/auth/register", "/api/auth/login", "/api/auth/password",
            "/api/auth/forgot", "/api/auth/reset", "/api/auth/verify");
    private final ConcurrentHashMap<String, Integer> hits = new ConcurrentHashMap<>();
    private volatile long minute;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return !GUARDED.contains(Paths.of(req).replaceAll("/+$", ""));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        long now = System.currentTimeMillis() / 60_000;
        if (now != minute) { minute = now; hits.clear(); }
        if (hits.merge(req.getRemoteAddr(), 1, Integer::sum) > PER_MINUTE) {
            res.setStatus(429);
            res.setContentType("application/json");
            res.getWriter().write("{\"error\":\"Too many attempts. Try again in a minute.\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
