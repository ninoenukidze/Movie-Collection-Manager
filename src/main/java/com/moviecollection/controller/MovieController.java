package com.moviecollection.controller;

import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.moviecollection.config.OpenApiConfig;
import com.moviecollection.dto.GenreAssignmentRequest;
import com.moviecollection.dto.MovieRequest;
import com.moviecollection.dto.MovieResponse;
import com.moviecollection.entity.WatchStatus;
import com.moviecollection.service.MovieService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping(value = "/api/movies", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Movies")
public class MovieController {

    private final MovieService movieService;

    public MovieController(MovieService movieService) {
        this.movieService = movieService;
    }

    // Example: GET /api/movies?page=0&size=5&sort=releaseYear,desc
    @GetMapping
    @Operation(summary = "List movies",
            description = "Paged and sorted, e.g. `?page=0&size=5&sort=releaseYear,desc`. Default: 10 per page, by title. "
                    + "Movies are created with `POST /api/directors/{directorId}/movies`.")
    public Page<MovieResponse> getAllMovies(
            @ParameterObject @PageableDefault(size = 10, sort = "title") Pageable pageable) {
        return movieService.getAllMovies(pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a movie by id")
    public MovieResponse getMovieById(@PathVariable Long id) {
        return movieService.getMovieById(id);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update a movie", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public MovieResponse updateMovie(@PathVariable Long id, @Valid @RequestBody MovieRequest request) {
        return movieService.updateMovie(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a movie", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public void deleteMovie(@PathVariable Long id) {
        movieService.deleteMovie(id);
    }

    // Example: GET /api/movies/search?title=matrix&watchStatus=WATCHED&page=0&size=5 (watchStatus is optional)
    @GetMapping("/search")
    @Operation(summary = "Search movies by title",
            description = "Case-insensitive 'contains' match, optionally filtered by watch status. Paged.")
    public Page<MovieResponse> searchMovies(
            @Parameter(description = "Part of the title, e.g. `incep`") @RequestParam String title,
            @Parameter(description = "Only movies with this watch status") @RequestParam(required = false) WatchStatus watchStatus,
            @ParameterObject @PageableDefault(size = 10, sort = "title") Pageable pageable) {
        return movieService.searchMovies(title, watchStatus, pageable);
    }

    // Example: GET /api/movies/top-rated?minRating=9 (default: 8)
    @GetMapping("/top-rated")
    @Operation(summary = "Top-rated movies", description = "Movies rated at least `minRating`, best rated first.")
    public List<MovieResponse> getTopRatedMovies(
            @Parameter(description = "Lowest rating to include (1-10)") @RequestParam(defaultValue = "8") int minRating) {
        return movieService.getTopRatedMovies(minRating);
    }

    // Example: GET /api/movies/by-genre?name=drama
    @GetMapping("/by-genre")
    @Operation(summary = "Movies of a genre", description = "Genre name match is case-insensitive.")
    public List<MovieResponse> getMoviesByGenre(
            @Parameter(description = "Genre name, e.g. `drama`") @RequestParam("name") String genreName) {
        return movieService.getMoviesByGenreName(genreName);
    }

    // Body example: { "genreIds": [1, 2] }
    @PutMapping(value = "/{id}/genres", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Assign genres to a movie",
            description = "Replaces the movie's genres with the given genre ids. Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public MovieResponse assignGenres(@PathVariable Long id, @Valid @RequestBody GenreAssignmentRequest request) {
        return movieService.assignGenres(id, request.genreIds());
    }

    // Send as multipart/form-data with the image in a field named "file"
    @PostMapping(value = "/{id}/poster", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload a poster image",
            description = "`multipart/form-data` with the image in the `file` field. Images only, max 10 MB. "
                    + "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public MovieResponse uploadPoster(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return movieService.uploadPoster(id, file);
    }
}
