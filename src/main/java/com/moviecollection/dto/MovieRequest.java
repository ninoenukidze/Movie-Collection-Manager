package com.moviecollection.dto;

import com.moviecollection.entity.WatchStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Data the client sends to create or update a movie
// Validation messages are keys in messages*.properties, so clients get them in their own language
public record MovieRequest(

        @NotBlank(message = "{validation.movie.title.required}")
        @Size(max = 150, message = "{validation.movie.title.size}")
        String title,

        @Size(max = 1000, message = "{validation.movie.description.size}")
        String description,

        @NotNull(message = "{validation.movie.releaseYear.required}")
        @Min(value = 1888, message = "{validation.movie.releaseYear.min}")
        @Max(value = 2100, message = "{validation.movie.releaseYear.max}")
        Integer releaseYear,

        // Optional: leave empty if the movie is not rated yet
        @Min(value = 1, message = "{validation.movie.rating.range}")
        @Max(value = 10, message = "{validation.movie.rating.range}")
        Integer rating,

        @NotNull(message = "{validation.movie.watchStatus.required}")
        WatchStatus watchStatus
) {
}
