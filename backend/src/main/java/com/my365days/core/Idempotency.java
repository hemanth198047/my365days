package com.my365days.core;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** A change sent with an Idempotency-Key is applied once, however often it is resent. */
@Component
public class Idempotency extends OncePerRequestFilter {
    private final Db db;

    Idempotency(Db db) {
        this.db = db;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader("Idempotency-Key");
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (key == null || key.length() > 80 || request.getMethod().equals("GET") || auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            chain.doFilter(request, response);
            return;
        }
        UUID user = UUID.fromString(jwt.getSubject());
        if (db.update("insert into idempotency_key(user_id, key) values (?,?) on conflict do nothing", user, key) == 0) {
            boolean done = db.find("select 1 from idempotency_key where user_id=? and key=? and done", user, key).isPresent();
            // 425: the first copy is still being processed, so the client should try again later.
            response.setStatus(done ? 200 : 425);
            response.setContentType("application/json");
            response.getWriter().write("{\"replayed\":true}");
            return;
        }
        boolean applied = false;
        try {
            chain.doFilter(request, response);
            applied = response.getStatus() < 400;
        } finally {
            if (applied) db.update("update idempotency_key set done = true where user_id=? and key=?", user, key);
            else db.update("delete from idempotency_key where user_id=? and key=?", user, key);
        }
    }
}
