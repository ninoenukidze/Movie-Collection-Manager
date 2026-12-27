package com.moviecollection.dto;

// Returned after a successful registration: a localized status message plus the new account
public record RegisterResponse(String message, UserProfileResponse user) {
}
