package com.moviecollection.controller;

import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

import com.moviecollection.config.OpenApiConfig;
import com.moviecollection.dto.DirectorRequest;
import com.moviecollection.dto.DirectorResponse;
import com.moviecollection.dto.MovieRequest;
import com.moviecollection.dto.MovieResponse;
import com.moviecollection.entity.WatchStatus;
import com.moviecollection.service.DirectorService;
import com.moviecollection.service.MovieService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping(value = "/api/directors", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Directors")
public class DirectorController {

    private final DirectorService directorService;
    private final MovieService movieService;

    // Constructor injection: Spring passes the services in automatically
    public DirectorController(DirectorService directorService, MovieService movieService) {
        this.directorService = directorService;
        this.movieService = movieService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a director", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public DirectorResponse createDirector(@Valid @RequestBody DirectorRequest request) {
        return directorService.createDirector(request);
    }

    // Example: GET /api/directors?page=0&size=5&sort=name,asc (default: newest first)
    @GetMapping
    @Operation(summary = "List directors",
            description = "Paged and sorted, e.g. `?page=0&size=5&sort=name,asc`. Default: 10 per page, newest first.")
    public Page<DirectorResponse> getAllDirectors(
            @ParameterObject
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return directorService.getAllDirectors(pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a director by id")
    public DirectorResponse getDirectorById(@PathVariable Long id) {
        return directorService.getDirectorById(id);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update a director", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public DirectorResponse updateDirector(@PathVariable Long id, @Valid @RequestBody DirectorRequest request) {
        return directorService.updateDirector(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a director and all of their movies", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public void deleteDirector(@PathVariable Long id) {
        directorService.deleteDirector(id);
    }

    // ---------- Movies of a director ----------

    @PostMapping(value = "/{directorId}/movies", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a movie for a director", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public MovieResponse createMovie(@PathVariable Long directorId, @Valid @RequestBody MovieRequest request) {
        return movieService.createMovie(directorId, request);
    }

    // Example: GET /api/directors/1/movies?watchStatus=WATCHED (watchStatus is optional)
    @GetMapping("/{directorId}/movies")
    @Operation(summary = "List the movies of a director", description = "Optionally filtered by watch status.")
    public List<MovieResponse> getDirectorMovies(
            @PathVariable Long directorId,
            @Parameter(description = "Only movies with this watch status")
            @RequestParam(required = false) WatchStatus watchStatus) {
        return movieService.getDirectorMovies(directorId, watchStatus);
    }
}
