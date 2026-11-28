package com.elibrary.borrow.security;

public class AuthenticatedUser {

    private final Long userId;
    private final String username;
    private final String role;

    public AuthenticatedUser(Long userId, String username, String role) {
        this.userId = userId;
        this.username = username;
        this.role = role;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }

    public boolean isPrivilegedStaff() {
        return "ROLE_LIBRARIAN".equals(role)
                || "ROLE_SUPER_ADMIN".equals(role)
                || "ROLE_ADMIN".equals(role);
    }
}
