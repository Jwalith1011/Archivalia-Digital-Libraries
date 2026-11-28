package com.elibrary.auth.entity;

import java.util.Arrays;
import java.util.Optional;

public enum AppRole {
    ROLE_STUDENT,
    ROLE_FACULTY,
    ROLE_RESEARCHER,
    ROLE_LIBRARIAN,
    ROLE_SUPER_ADMIN;

    public static Optional<AppRole> fromString(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase();
        if (!normalized.startsWith("ROLE_")) {
            normalized = "ROLE_" + normalized;
        }
        String finalNormalized = normalized;
        return Arrays.stream(values())
                .filter(r -> r.name().equals(finalNormalized))
                .findFirst();
    }

    public boolean isStaffRole() {
        return this == ROLE_LIBRARIAN || this == ROLE_SUPER_ADMIN;
    }
}
