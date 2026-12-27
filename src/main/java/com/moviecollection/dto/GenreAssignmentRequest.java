package com.moviecollection.dto;

import java.util.Set;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

// Ids of the genres that should be assigned to a movie, e.g. { "genreIds": [1, 2] }
// Validation messages are keys in messages*.properties, so clients get them in their own language
public record GenreAssignmentRequest(

        @NotEmpty(message = "{validation.genreIds.required}")
        Set<@NotNull(message = "{validation.genreIds.element.required}") Long> genreIds
) {
}
