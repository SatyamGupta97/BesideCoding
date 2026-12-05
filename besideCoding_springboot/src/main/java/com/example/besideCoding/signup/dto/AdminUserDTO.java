package com.example.besideCoding.signup.dto;

import java.sql.Timestamp;

import com.example.besideCoding.signup.model.Users;

public record AdminUserDTO(int id, String name, String email, String status, boolean admin, Timestamp createdDate) {

    public static AdminUserDTO from(Users user) {
        return new AdminUserDTO(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getStatus() == null ? null : user.getStatus().name(),
                user.is_admin(),
                user.getCreated_date());
    }
}
