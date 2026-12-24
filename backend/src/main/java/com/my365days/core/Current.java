package com.my365days.core;

import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** The signed-in user and their workspace. Every data query must be scoped by workspace(). */
@Component
public class Current {
    private final Db db;

    public Current(Db db) {
        this.db = db;
    }

    public UUID user() {
        var jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return UUID.fromString(jwt.getSubject());
    }

    public UUID workspace() {
        return (UUID) db.find("select id from workspace where owner_id = ?", user())
                .orElseThrow(() -> new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Account no longer exists"))
                .get("id");
    }
}
