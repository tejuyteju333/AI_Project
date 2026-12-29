package web;

/**
 * Represents a registered user (STUDENT or ADMIN) with registration date and active status.
 */
public class User {
    private final String id;
    private final String name;
    private final String email;
    private String passwordHash;
    private final String role;
    private final String registeredAt;
    private boolean enabled;

    public User(String id, String name, String email, String passwordHash, String role) {
        this(id, name, email, passwordHash, role, "2026-12-11 00:00:00", true);
    }

    public User(String id, String name, String email, String passwordHash, String role,
                String registeredAt, boolean enabled) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.registeredAt = registeredAt == null ? "" : registeredAt;
        this.enabled = enabled;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRole() { return role; }
    public String getRegisteredAt() { return registeredAt; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isAdmin() { return "ADMIN".equalsIgnoreCase(role); }
}
