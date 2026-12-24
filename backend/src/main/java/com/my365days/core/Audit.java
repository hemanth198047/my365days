package com.my365days.core;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A record of security relevant actions on an account: who, what, when, from which address and the outcome. Request bodies
 * are never stored. Entries are kept for a year and go with the account when it is deleted.
 */
@Component
public class Audit extends OncePerRequestFilter {
    private static final Pattern WATCHED = Pattern.compile(
            "^(GET /api/account/export|(POST|PUT|PATCH|DELETE) /api/(account|auth/password|auth/me|connections|billing/checkout|family($|/(join|invites|members|leave|sharing))|ai/settings|calendar/feed|calendar/import|templates|notifications|workbook)).*");

    private final Db db;

    Audit(Db db) {
        this.db = db;
    }

    public void record(UUID user, String action, int status, String ip) {
        db.update("insert into audit_event(user_id, action, status, ip) values (?,?,?,?)", user, action, status, ip);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String action = request.getMethod() + " " + request.getRequestURI();
        var auth = SecurityContextHolder.getContext().getAuthentication();
        boolean watched = auth != null && auth.getPrincipal() instanceof Jwt && WATCHED.matcher(action).matches();
        int status = 500;
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            if (watched) {
                UUID user = UUID.fromString(((Jwt) auth.getPrincipal()).getSubject());
                // Nothing to record against once the account itself has been deleted.
                if (db.find("select 1 from app_user where id = ?", user).isPresent())
                    record(user, action, status, request.getRemoteAddr());
            }
        }
    }

    @Scheduled(fixedDelayString = "PT12H")
    public void expire() {
        db.update("delete from audit_event where at < now() - interval '365 days'");
    }
}
