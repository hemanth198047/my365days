package com.my365days.billing;

import com.my365days.core.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** What each plan may do. Reading and exporting data is never restricted. */
@Service
public class Entitlements {
    public enum Plan { FREE, PREMIUM, FAMILY, BUSINESS }

    public record Limits(int activeGoals, int aiRequestsPerDay, boolean family, boolean business) {}

    static final int TRIAL_DAYS = 14;
    private static final Limits OPEN = new Limits(Integer.MAX_VALUE, Integer.MAX_VALUE, true, true);

    private final Db db;
    private final boolean enforce;

    Entitlements(Db db, @Value("${billing.enforce}") boolean enforce) {
        this.db = db;
        this.enforce = enforce;
    }

    public static Limits limits(Plan plan) {
        return switch (plan) {
            case FREE -> new Limits(5, 5, false, false);
            case PREMIUM -> new Limits(Integer.MAX_VALUE, 50, false, false);
            case FAMILY -> new Limits(Integer.MAX_VALUE, 100, true, false);
            case BUSINESS -> new Limits(Integer.MAX_VALUE, 200, true, true);
        };
    }

    /** A paid plan until it lapses, then free. A new free account gets everything for the trial period. */
    public static Plan effective(Plan plan, Instant until, Instant created, Instant now) {
        if (plan != Plan.FREE && (until == null || until.isAfter(now))) return plan;
        if (plan == Plan.FREE && created.plus(TRIAL_DAYS, ChronoUnit.DAYS).isAfter(now)) return Plan.BUSINESS;
        return Plan.FREE;
    }

    public Map<String, Object> describe(UUID ws) {
        var u = db.one("select u.plan, u.plan_until, u.created_at from app_user u join workspace w on w.owner_id = u.id where w.id = ?", ws);
        Instant created = (Instant) u.get("createdAt");
        Plan stored = Plan.valueOf((String) u.get("plan"));
        Plan now = effective(stored, (Instant) u.get("planUntil"), created, Instant.now());
        Limits l = enforce ? limits(now) : OPEN;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("enforced", enforce);
        out.put("plan", stored);
        out.put("effective", now);
        out.put("planUntil", u.get("planUntil"));
        out.put("trialEnds", stored == Plan.FREE ? created.plus(TRIAL_DAYS, ChronoUnit.DAYS) : null);
        out.put("limits", l);
        return out;
    }

    private Limits of(UUID ws) {
        return (Limits) describe(ws).get("limits");
    }

    public int aiRequestsPerDay(UUID ws) {
        return of(ws).aiRequestsPerDay();
    }

    public void requireGoalRoom(UUID ws) {
        int limit = of(ws).activeGoals();
        int have = (Integer) db.one("select count(*)::int as n from goal where workspace_id = ? and status not in ('ACHIEVED','CANCELLED')", ws).get("n");
        if (have >= limit) throw upgrade("Your plan allows " + limit + " active goals");
    }

    public void requireFamily(UUID ws) {
        if (!of(ws).family()) throw upgrade("Starting a family space needs the Family plan");
    }

    public void requireBusiness(UUID ws) {
        if (!of(ws).business()) throw upgrade("Adding business records needs the Business plan");
    }

    private static ApiException upgrade(String message) {
        return new ApiException(HttpStatus.PAYMENT_REQUIRED, message);
    }
}
