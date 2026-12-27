package com.moviecollection.dto;

import java.time.LocalDateTime;

import com.moviecollection.entity.AppUser;
import com.moviecollection.entity.Role;

// User data returned to the client (the password hash is never included)
public record UserProfileResponse(Long id, String username, Role role, LocalDateTime createdAt) {

    // Converts an AppUser entity into a response object
    public static UserProfileResponse from(AppUser user) {
        return new UserProfileResponse(user.getId(), user.getUsername(), user.getRole(), user.getCreatedAt());
    }
}
