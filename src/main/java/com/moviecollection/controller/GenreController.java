package com.moviecollection.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.moviecollection.config.OpenApiConfig;
import com.moviecollection.dto.GenreRequest;
import com.moviecollection.dto.GenreResponse;
import com.moviecollection.service.GenreService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping(value = "/api/genres", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Genres")
public class GenreController {

    private final GenreService genreService;

    public GenreController(GenreService genreService) {
        this.genreService = genreService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a genre", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public GenreResponse createGenre(@Valid @RequestBody GenreRequest request) {
        return genreService.createGenre(request);
    }

    @GetMapping
    @Operation(summary = "List all genres", description = "Sorted alphabetically by name.")
    public List<GenreResponse> getAllGenres() {
        return genreService.getAllGenres();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a genre by id")
    public GenreResponse getGenreById(@PathVariable Long id) {
        return genreService.getGenreById(id);
    }

    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Rename a genre", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public GenreResponse updateGenre(@PathVariable Long id, @Valid @RequestBody GenreRequest request) {
        return genreService.updateGenre(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a genre",
            description = "The genre is also removed from every movie that had it. Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public void deleteGenre(@PathVariable Long id) {
        genreService.deleteGenre(id);
    }
}
