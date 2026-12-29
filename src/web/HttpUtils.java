package web;

import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility helpers for form parsing, cookies, redirects, and role-scoped access checks.
 */
public class HttpUtils {

    public static Map<String, List<String>> parseFormBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            String body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            return parseUrlEncoded(body);
        }
    }

    public static Map<String, List<String>> parseQuery(HttpExchange exchange) {
        String rawQuery = exchange.getRequestURI().getRawQuery();
        return parseUrlEncoded(rawQuery == null ? "" : rawQuery);
    }

    public static String firstParam(Map<String, List<String>> params, String key) {
        List<String> values = params.get(key);
        return (values == null || values.isEmpty()) ? "" : values.get(0);
    }

    private static Map<String, List<String>> parseUrlEncoded(String raw) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            int idx = pair.indexOf('=');
            String key = idx >= 0 ? decode(pair.substring(0, idx)) : decode(pair);
            String val = idx >= 0 ? decode(pair.substring(idx + 1)) : "";
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(val);
        }
        return map;
    }

    private static String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    public static void sendHtml(HttpExchange exchange, int statusCode, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    public static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(302, -1);
        exchange.close();
    }

    public static void setSessionCookie(HttpExchange exchange, String token) {
        exchange.getResponseHeaders().add("Set-Cookie",
                SessionManager.COOKIE_NAME + "=" + token + "; Path=/; HttpOnly; SameSite=Lax");
    }

    public static void clearSessionCookie(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Set-Cookie",
                SessionManager.COOKIE_NAME + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
    }

    public static User requireAuthenticated(HttpExchange exchange, SessionManager sessions, String loginUrl) throws IOException {
        User user = sessions.getSessionUser(exchange);
        if (user == null) {
            redirect(exchange, loginUrl);
            return null;
        }
        return user;
    }

    public static User requireRole(HttpExchange exchange, SessionManager sessions,
                                   String requiredRole, String loginUrl) throws IOException {
        User user = requireAuthenticated(exchange, sessions, loginUrl);
        if (user == null) return null;
        if (!requiredRole.equalsIgnoreCase(user.getRole())) {
            sendHtml(exchange, 403, HtmlTemplates.renderForbidden(user));
            return null;
        }
        return user;
    }
}
