package web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Handles salted SHA-256 auth, role-scoped logins, 5-attempt lockout, admin settings, and student password resets.
 */
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_MILLIS = 60_000L; // 1 minute
    private static final long RESET_EXPIRY_MILLIS = 15L * 60L * 1000L; // 15 minutes
    private static final int MAX_RESETS_PER_HOUR = 3;
    private static final long ONE_HOUR_MILLIS = 3_600_000L;

    public static class LoginResult {
        private final User user;
        private final boolean locked;
        private final String errorMessage;

        public LoginResult(User user, boolean locked, String errorMessage) {
            this.user = user;
            this.locked = locked;
            this.errorMessage = errorMessage;
        }

        public User getUser() { return user; }
        public boolean isLocked() { return locked; }
        public String getErrorMessage() { return errorMessage; }
    }

    private static class AttemptWindow {
        int failedCount = 0;
        long lockedUntilMillis = 0L;
    }

    private final DataStore dataStore;
    private final Map<String, AttemptWindow> loginAttempts = new ConcurrentHashMap<>();
    private final Map<String, List<Long>> resetRateLimits = new ConcurrentHashMap<>();

    public AuthService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    public boolean seedAdminIfMissing() {
        for (User u : dataStore.getUsers()) {
            if (u.isAdmin()) return false;
        }
        String envPass = System.getenv("ADMIN_PASSWORD");
        String password = (envPass != null && !envPass.isBlank()) ? envPass : "Admin@123";
        String hash = hashPassword(password);
        dataStore.createUser("Admin", "admin@group15.com", hash, "ADMIN");
        return true;
    }

    public User registerStudent(String name, String email, String password) {
        return registerStudent(name, email, password, password);
    }

    public User registerStudent(String name, String email, String password, String confirmPassword) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }
        if (dataStore.findUserByEmail(cleanEmail) != null) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        String hash = hashPassword(password);
        return dataStore.createUser(name.trim(), cleanEmail, hash, "STUDENT");
    }

    /** Legacy helper used by tests without portal enforcement. */
    public User login(String email, String password) {
        if (email == null || password == null) return null;
        User user = dataStore.findUserByEmail(email.trim().toLowerCase());
        if (user == null || !user.isEnabled()) return null;
        return verifyPassword(password, user.getPasswordHash()) ? user : null;
    }

    /** Role-enforced login with 1-minute lockout after 5 failed attempts for that email. */
    public LoginResult loginForRole(String email, String password, String requiredRole) {
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        if (cleanEmail.isEmpty() || password == null || password.isEmpty()) {
            return new LoginResult(null, false, "Invalid email or password.");
        }

        long now = System.currentTimeMillis();
        AttemptWindow window = loginAttempts.computeIfAbsent(cleanEmail, k -> new AttemptWindow());
        synchronized (window) {
            if (window.lockedUntilMillis > now) {
                return new LoginResult(null, true,
                        "Too many failed login attempts. Please wait 1 minute and try again.");
            }
            if (window.lockedUntilMillis > 0 && now >= window.lockedUntilMillis) {
                window.failedCount = 0;
                window.lockedUntilMillis = 0;
            }
        }

        User user = dataStore.findUserByEmail(cleanEmail);
        boolean valid = user != null
                && user.isEnabled()
                && requiredRole.equalsIgnoreCase(user.getRole())
                && verifyPassword(password, user.getPasswordHash());

        if (valid) {
            loginAttempts.remove(cleanEmail);
            return new LoginResult(user, false, null);
        }

        synchronized (window) {
            window.failedCount++;
            if (window.failedCount >= MAX_FAILED_ATTEMPTS) {
                window.lockedUntilMillis = now + LOCKOUT_MILLIS;
                return new LoginResult(null, true,
                        "Too many failed login attempts. Login locked for 1 minute.");
            }
        }
        return new LoginResult(null, false, "Invalid email or password.");
    }

    public void changeAdminPassword(User admin, String currentPassword, String newPassword, String confirmPassword) {
        if (admin == null || !admin.isAdmin()) {
            throw new IllegalArgumentException("Admin access required.");
        }
        if (currentPassword == null || !verifyPassword(currentPassword, admin.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException("New password must be at least 8 characters.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("New password and confirmation do not match.");
        }
        dataStore.updateUserPasswordHash(admin.getId(), hashPassword(newPassword));
    }

    public User createAdminAccount(String name, String email, String password, String confirmPassword) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Admin name is required.");
        }
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        if (!EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }
        if (dataStore.findUserByEmail(cleanEmail) != null) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        return dataStore.createUser(name.trim(), cleanEmail, hashPassword(password), "ADMIN");
    }

    /**
     * Generates a 32-byte SecureRandom token (SHA-256 hashed in CSV) for active student accounts only.
     * Rate-limited to 3 requests per email per hour without leaking account existence.
     * Returns the raw token only for testing/internal use; callers must never reveal it in HTTP responses.
     */
    public String requestStudentPasswordReset(String email, MailService mailService) {
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        if (cleanEmail.isEmpty()) return null;

        long now = System.currentTimeMillis();
        List<Long> stamps = resetRateLimits.computeIfAbsent(cleanEmail, k -> new ArrayList<>());
        synchronized (stamps) {
            stamps.removeIf(ts -> now - ts > ONE_HOUR_MILLIS);
            if (stamps.size() >= MAX_RESETS_PER_HOUR) {
                return null; // Rate-limited quietly; caller still shows generic message
            }
            stamps.add(now);
        }

        User user = dataStore.findUserByEmail(cleanEmail);
        if (user == null || user.isAdmin() || !user.isEnabled()) {
            return null; // Never reset admin accounts via email and never reveal existence
        }

        byte[] tokenBytes = new byte[32];
        RANDOM.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash = sha256Hex(rawToken);
        dataStore.addResetToken(new ResetToken(tokenHash, user.getId(), now + RESET_EXPIRY_MILLIS, false));

        String link = mailService.getBaseUrl() + "/student/reset?token=" + rawToken;
        String body = "Hello " + user.getName() + ",\n\n"
                + "We received a request to reset your CourseAI Student password.\n"
                + "Open the link below within 15 minutes to choose a new password:\n\n"
                + link + "\n\n"
                + "If you did not request this, you can safely ignore this email.";
        mailService.sendAsync(user.getEmail(), "CourseAI Password Reset", body,
                "reset link for " + user.getEmail() + ": " + link);
        return rawToken;
    }

    public ResetToken validateResetToken(String rawToken) {
        if (rawToken == null || rawToken.trim().isEmpty()) return null;
        String hash = sha256Hex(rawToken.trim());
        ResetToken rt = dataStore.findResetTokenByHash(hash);
        if (rt == null || rt.isUsed() || rt.isExpired(System.currentTimeMillis())) {
            return null;
        }
        User user = dataStore.findUserById(rt.getUserId());
        if (user == null || user.isAdmin() || !user.isEnabled()) {
            return null;
        }
        return rt;
    }

    public void resetPasswordWithToken(String rawToken, String newPassword, String confirmPassword,
                                       SessionManager sessionManager, MailService mailService) {
        ResetToken rt = validateResetToken(rawToken);
        if (rt == null) {
            throw new IllegalArgumentException("This password reset link is invalid or has expired.");
        }
        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }
        User user = dataStore.findUserById(rt.getUserId());
        dataStore.updateUserPasswordHash(user.getId(), hashPassword(newPassword));
        dataStore.markResetTokenUsed(rt.getTokenHash());
        if (sessionManager != null) {
            sessionManager.invalidateUserSessions(user.getId());
        }
        if (mailService != null && mailService.isConfigured()) {
            mailService.sendAsync(user.getEmail(), "CourseAI Password Changed",
                    "Hello " + user.getName() + ",\n\nYour password was changed successfully.",
                    "password changed confirmation for " + user.getEmail());
        }
    }

    public static String hashPassword(String plainPassword) {
        byte[] saltBytes = new byte[16];
        RANDOM.nextBytes(saltBytes);
        String saltHex = toHex(saltBytes);
        return saltHex + ":" + sha256Hex(saltHex + ":" + plainPassword);
    }

    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (storedHash == null || !storedHash.contains(":")) return false;
        String[] parts = storedHash.split(":", 2);
        String expected = parts[1];
        String actual = sha256Hex(parts[0] + ":" + plainPassword);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
