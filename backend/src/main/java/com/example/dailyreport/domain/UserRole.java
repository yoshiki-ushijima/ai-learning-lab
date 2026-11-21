package com.example.dailyreport.domain;

public enum UserRole {
    EMPLOYEE,
    MANAGER,
    ADMIN;

    public static UserRole fromDatabase(String value) {
        try {
            return UserRole.valueOf(value);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new IllegalStateException("Unsupported user role in the database", exception);
        }
    }
}
