package com.moviecollection.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Data the client sends to create or update a director
// Validation messages are keys in messages*.properties, so clients get them in their own language
public record DirectorRequest(

        @NotBlank(message = "{validation.director.name.required}")
        @Size(max = 100, message = "{validation.director.name.size}")
        String name,

        @Size(max = 60, message = "{validation.director.country.size}")
        String country
) {
}
