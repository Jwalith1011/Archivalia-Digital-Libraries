package com.elibrary.auth.dto;

public class ValidateResponse {

    private boolean valid;
    private Long userId;
    private String username;
    private String role;
    private String message;

    public ValidateResponse() {
    }

    public ValidateResponse(boolean valid, Long userId, String username, String role, String message) {
        this.valid = valid;
        this.userId = userId;
        this.username = username;
        this.role = role;
        this.message = message;
    }

    public boolean isValid() {
        return valid;
    }

    public void setValid(boolean valid) {
        this.valid = valid;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}