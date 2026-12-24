package com.my365days.core;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;

public final class Paths {
    private Paths() {}

    /**
     * The address as the application routes it, with escapes such as %66 decoded. A check made on the raw address can be
     * stepped around by spelling it differently, so access checks use this.
     */
    public static String of(HttpServletRequest request) {
        return request.getServletPath() + Objects.toString(request.getPathInfo(), "");
    }
}
