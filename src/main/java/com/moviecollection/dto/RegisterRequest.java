package com.moviecollection.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Data the client sends to create a new user account
// Validation messages are keys in messages*.properties, so clients get them in their own language
public record RegisterRequest(

        @Schema(example = "alice")
        @NotBlank(message = "{validation.username.required}")
        @Size(min = 3, max = 50, message = "{validation.username.size}")
        @Pattern(regexp = "^[A-Za-z0-9._-]*$",
                message = "{validation.username.pattern}")
        String username,

        // BCrypt only uses the first 72 bytes of a password, so longer passwords are rejected
        @Schema(example = "secret123")
        @NotBlank(message = "{validation.password.required}")
        @Size(min = 6, max = 72, message = "{validation.password.size}")
        String password
) {
}
