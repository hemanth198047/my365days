package com.my365days.family;

import com.my365days.core.Paths;
import com.my365days.core.Db;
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

/** Refuses AI and money requests from an account whose parent has switched them off. */
@Component
public class ParentalFilter extends OncePerRequestFilter {
    private final Db db;

    ParentalFilter(Db db) {
        this.db = db;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        return column(req) == null;
    }

    private static String column(HttpServletRequest req) {
        String path = Paths.of(req);
        if (path.startsWith("/api/ai/") && !req.getMethod().equals("GET") || path.equals("/api/onboarding/chat")) return "ai_allowed";
        if (path.startsWith("/api/finance") || path.startsWith("/api/money") || path.equals("/api/imports/sales") || path.equals("/api/import/commit")) return "money_allowed";
        return null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        // The column name is one of two constants above.
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt && db.find(
                "select 1 from family_member m join workspace w on w.id = m.workspace_id where w.owner_id = ? and not m." + column(req),
                UUID.fromString(jwt.getSubject())).isPresent()) {
            res.setStatus(403);
            res.setContentType("application/json");
            res.getWriter().write("{\"error\":\"A parent has switched this off for your account\"}");
            return;
        }
        chain.doFilter(req, res);
    }
}
