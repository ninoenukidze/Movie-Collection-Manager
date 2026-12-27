package com.moviecollection.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Data the client sends to create a genre
// Validation messages are keys in messages*.properties, so clients get them in their own language
public record GenreRequest(

        @NotBlank(message = "{validation.genre.name.required}")
        @Size(max = 50, message = "{validation.genre.name.size}")
        String name
) {
}
