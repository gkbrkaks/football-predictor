package com.ninetyduel.i18n;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Locale;
import java.util.Set;

/** The languages the apps offer and how a request tells the server which one it uses. */
public final class Languages {

    public static final String HEADER = "X-App-Language";
    public static final Set<String> SUPPORTED = Set.of("tr", "en", "de", "es", "pt", "fr", "it", "nl", "ru", "az");

    private Languages() {
    }

    /** A supported language code, or null. Accepts "pt-BR", "EN" etc. */
    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String code = value.trim().toLowerCase(Locale.ROOT);
        int dash = code.indexOf('-');
        if (dash > 0) {
            code = code.substring(0, dash);
        }
        return SUPPORTED.contains(code) ? code : null;
    }

    public static String fromRequest(HttpServletRequest request) {
        return request == null ? null : normalize(request.getHeader(HEADER));
    }

    /** The language the current HTTP request asked for, or null outside a request / without the header. */
    public static String currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return fromRequest(attrs.getRequest());
        }
        return null;
    }
}
