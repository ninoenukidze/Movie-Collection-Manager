package com.moviecollection.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moviecollection.dto.GenreRequest;
import com.moviecollection.dto.GenreResponse;
import com.moviecollection.entity.Genre;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.repository.GenreRepository;
import com.moviecollection.repository.MovieRepository;

@Service
public class GenreService {

    private static final Logger log = LoggerFactory.getLogger(GenreService.class);

    private final GenreRepository genreRepository;
    private final MovieRepository movieRepository;

    public GenreService(GenreRepository genreRepository, MovieRepository movieRepository) {
        this.genreRepository = genreRepository;
        this.movieRepository = movieRepository;
    }

    @Transactional
    public GenreResponse createGenre(GenreRequest request) {
        Genre genre = new Genre();
        genre.setName(request.name());
        Genre saved = genreRepository.save(genre);
        log.info("Genre created: id={}, name='{}'", saved.getId(), saved.getName());
        return GenreResponse.from(saved);
    }

    // All genres in alphabetical order
    @Transactional(readOnly = true)
    public List<GenreResponse> getAllGenres() {
        return genreRepository.findAll(Sort.by("name")).stream()
                .map(GenreResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public GenreResponse getGenreById(Long id) {
        return GenreResponse.from(findGenre(id));
    }

    @Transactional
    public GenreResponse updateGenre(Long id, GenreRequest request) {
        Genre genre = findGenre(id);
        genre.setName(request.name());
        log.info("Genre renamed: id={}, name='{}'", id, genre.getName());
        // No save() needed: changes to a loaded entity are written when the transaction commits
        return GenreResponse.from(genre);
    }

    // Removes the genre from every movie that uses it (rows in movie_genres), then deletes the genre itself
    @Transactional
    public void deleteGenre(Long id) {
        Genre genre = findGenre(id);
        movieRepository.findByGenresId(id)
                .forEach(movie -> movie.getGenres().remove(genre));
        genreRepository.delete(genre);
        log.info("Genre deleted: id={}", id);
    }

    private Genre findGenre(Long id) {
        return genreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Genre", id));
    }
}
