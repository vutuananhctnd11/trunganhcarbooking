package com.example.trunganhcar.enums;

public enum Role {
    ROLE_DRIVER,
    ROLE_ADMIN;

    public static Role fromString(String roleStr) {
        if (roleStr == null || roleStr.isBlank()) {
            return ROLE_DRIVER;
        }
        String normalized = roleStr.trim().toUpperCase();
        if ("ADMIN".equals(normalized) || "ROLE_ADMIN".equals(normalized)) {
            return ROLE_ADMIN;
        }
        return ROLE_DRIVER;
    }
}

