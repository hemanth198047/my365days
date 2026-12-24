package com.my365days.billing;

import com.my365days.core.Current;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class PlanController {
    private final Entitlements entitlements;
    private final Current current;

    PlanController(Entitlements entitlements, Current current) {
        this.entitlements = entitlements;
        this.current = current;
    }

    @GetMapping("/api/plan")
    public Map<String, Object> plan() {
        return entitlements.describe(current.workspace());
    }
}
