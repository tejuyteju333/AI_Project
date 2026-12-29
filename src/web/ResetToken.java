package web;

/**
 * Stores a hashed password-reset token record in data/reset_tokens.csv.
 */
public class ResetToken {
    private final String tokenHash;
    private final String userId;
    private final long expiresAtMillis;
    private boolean used;

    public ResetToken(String tokenHash, String userId, long expiresAtMillis, boolean used) {
        this.tokenHash = tokenHash;
        this.userId = userId;
        this.expiresAtMillis = expiresAtMillis;
        this.used = used;
    }

    public String getTokenHash() { return tokenHash; }
    public String getUserId() { return userId; }
    public long getExpiresAtMillis() { return expiresAtMillis; }
    public boolean isUsed() { return used; }
    public void setUsed(boolean used) { this.used = used; }

    public boolean isExpired(long nowMillis) {
        return nowMillis > expiresAtMillis;
    }
}
