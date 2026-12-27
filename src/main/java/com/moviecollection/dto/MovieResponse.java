package com.moviecollection.dto;

import java.util.List;

import com.moviecollection.entity.Movie;
import com.moviecollection.entity.WatchStatus;

// Movie data returned to the client
public record MovieResponse(
        Long id,
        String title,
        String description,
        Integer releaseYear,
        Integer rating,
        WatchStatus watchStatus,
        String posterPath,
        Long directorId,
        List<GenreResponse> genres
) {

    // Converts a Movie entity into a response object
    public static MovieResponse from(Movie movie) {
        List<GenreResponse> genres = movie.getGenres().stream()
                .map(GenreResponse::from)
                .toList();

        return new MovieResponse(
                movie.getId(),
                movie.getTitle(),
                movie.getDescription(),
                movie.getReleaseYear(),
                movie.getRating(),
                movie.getWatchStatus(),
                movie.getPosterPath(),
                movie.getDirector().getId(),
                genres);
    }
}
