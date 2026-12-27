package com.moviecollection.dto;

import com.moviecollection.entity.Genre;

// Genre data returned to the client
public record GenreResponse(Long id, String name) {

    // Converts a Genre entity into a response object
    public static GenreResponse from(Genre genre) {
        return new GenreResponse(genre.getId(), genre.getName());
    }
}
