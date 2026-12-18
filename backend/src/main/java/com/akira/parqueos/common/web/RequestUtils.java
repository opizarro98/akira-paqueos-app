package com.akira.parqueos.common.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

public final class RequestUtils {

    private RequestUtils() {
    }

    public static Optional<HttpServletRequest> requestActual() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? Optional.of(attrs.getRequest())
                : Optional.empty();
    }

    /** IP del cliente (server.forward-headers-strategy resuelve X-Forwarded-For). */
    public static String ipCliente() {
        return requestActual().map(HttpServletRequest::getRemoteAddr).orElse(null);
    }

    public static String userAgent() {
        return requestActual()
                .map(r -> r.getHeader("User-Agent"))
                .map(ua -> ua.length() > 300 ? ua.substring(0, 300) : ua)
                .orElse(null);
    }
}
