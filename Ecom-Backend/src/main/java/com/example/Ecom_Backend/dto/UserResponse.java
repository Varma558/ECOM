package com.example.Ecom_Backend.dto;

import com.example.Ecom_Backend.model.User;

public record UserResponse(Long id, String sub, String email, String displayName) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getKeycloakId(), user.getEmail(), user.getDisplayName());
    }
}
