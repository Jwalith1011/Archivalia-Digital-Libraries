package com.elibrary.auth.dto;

import com.elibrary.auth.entity.User;
import java.time.LocalDateTime;

public class UserSummaryResponse {

    private Long id;
    private String username;
    private String email;
    private String role;
    private String fullName;
    private LocalDateTime createdAt;

    public UserSummaryResponse() {
    }

    public static UserSummaryResponse fromEntity(User user) {
        UserSummaryResponse res = new UserSummaryResponse();
        res.setId(user.getId());
        res.setUsername(user.getUsername());
        res.setEmail(user.getEmail());
        res.setRole(user.getRole());
        res.setFullName(user.getFullName());
        res.setCreatedAt(user.getCreatedAt());
        return res;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
