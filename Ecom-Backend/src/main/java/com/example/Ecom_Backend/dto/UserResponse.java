package com.example.Ecom_Backend.dto;

import com.example.Ecom_Backend.model.User;

public record UserResponse(Long id, String email, String role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole().name());
    }
}
