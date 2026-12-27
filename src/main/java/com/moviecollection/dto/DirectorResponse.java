package com.moviecollection.dto;

import java.time.LocalDateTime;

import com.moviecollection.entity.Director;

// Director data returned to the client
public record DirectorResponse(Long id, String name, String country, LocalDateTime createdAt) {

    // Converts a Director entity into a response object
    public static DirectorResponse from(Director director) {
        return new DirectorResponse(
                director.getId(),
                director.getName(),
                director.getCountry(),
                director.getCreatedAt());
    }
}
