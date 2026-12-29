package web;

import com.sun.net.httpserver.HttpExchange;
import web.SkillAssessmentService.AssessmentFlowState;

import java.security.SecureRandom;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory session store with random cookie tokens and 30-minute idle expiry.
 */
public class SessionManager {
    public static final String COOKIE_NAME = "SESSION_ID";
    public static final long DEFAULT_IDLE_TIMEOUT_MILLIS = 30L * 60L * 1000L;

    private static final SecureRandom RANDOM = new SecureRandom();

    private static class SessionEntry {
        final User user;
        final AssessmentFlowState assessmentState = new AssessmentFlowState();
        volatile long lastAccessedMillis;

        SessionEntry(User user, long now) {
            this.user = user;
            this.lastAccessedMillis = now;
        }
    }

    private final Map<String, SessionEntry> sessions = new ConcurrentHashMap<>();
    private volatile long idleTimeoutMillis = DEFAULT_IDLE_TIMEOUT_MILLIS;

    public void setIdleTimeoutMillis(long idleTimeoutMillis) {
        this.idleTimeoutMillis = idleTimeoutMillis;
    }

    public String createSession(User user) {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        StringBuilder token = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            token.append(String.format("%02x", b));
        }
        String tok = token.toString();
        sessions.put(tok, new SessionEntry(user, System.currentTimeMillis()));
        return tok;
    }

    public String extractToken(HttpExchange exchange) {
        String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
        if (cookieHeader == null || cookieHeader.isEmpty()) {
            return null;
        }
        for (String part : cookieHeader.split(";")) {
            String trimmed = part.trim();
            if (trimmed.startsWith(COOKIE_NAME + "=")) {
                return trimmed.substring(COOKIE_NAME.length() + 1).trim();
            }
        }
        return null;
    }

    public User getSessionUser(HttpExchange exchange) {
        String token = extractToken(exchange);
        return getSessionUserByToken(token);
    }

    public User getSessionUserByToken(String token) {
        if (token == null) return null;
        SessionEntry entry = sessions.get(token);
        if (entry == null) return null;

        long now = System.currentTimeMillis();
        if (now - entry.lastAccessedMillis > idleTimeoutMillis || !entry.user.isEnabled()) {
            sessions.remove(token);
            return null;
        }
        entry.lastAccessedMillis = now;
        return entry.user;
    }

    public AssessmentFlowState getAssessmentState(HttpExchange exchange) {
        String token = extractToken(exchange);
        if (token == null) return null;
        SessionEntry entry = sessions.get(token);
        return entry == null ? null : entry.assessmentState;
    }

    public void destroySession(HttpExchange exchange) {
        String token = extractToken(exchange);
        if (token != null) {
            sessions.remove(token);
        }
    }

    public void invalidateUserSessions(String userId) {
        Iterator<Map.Entry<String, SessionEntry>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, SessionEntry> e = it.next();
            if (e.getValue().user.getId().equals(userId)) {
                it.remove();
            }
        }
    }
}
