package com.moviecollection.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.moviecollection.dto.MovieRequest;
import com.moviecollection.dto.MovieResponse;
import com.moviecollection.entity.Director;
import com.moviecollection.entity.Genre;
import com.moviecollection.entity.Movie;
import com.moviecollection.entity.WatchStatus;
import com.moviecollection.exception.InvalidFileException;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.repository.DirectorRepository;
import com.moviecollection.repository.GenreRepository;
import com.moviecollection.repository.MovieRepository;

@Service
public class MovieService {

    private static final Logger log = LoggerFactory.getLogger(MovieService.class);

    // Best rated first; movies with the same rating are ordered by title
    private static final Sort HIGHEST_RATING_FIRST = Sort.by(Sort.Direction.DESC, "rating").and(Sort.by("title"));

    private final MovieRepository movieRepository;
    private final DirectorRepository directorRepository;
    private final GenreRepository genreRepository;
    private final FileStorageService fileStorageService;

    public MovieService(MovieRepository movieRepository,
                        DirectorRepository directorRepository,
                        GenreRepository genreRepository,
                        FileStorageService fileStorageService) {
        this.movieRepository = movieRepository;
        this.directorRepository = directorRepository;
        this.genreRepository = genreRepository;
        this.fileStorageService = fileStorageService;
    }

    // ---------- Create / read / update / delete ----------

    @Transactional
    public MovieResponse createMovie(Long directorId, MovieRequest request) {
        Director director = directorRepository.findById(directorId)
                .orElseThrow(() -> new ResourceNotFoundException("Director", directorId));

        Movie movie = new Movie();
        movie.setDirector(director);
        copyRequestToMovie(request, movie);
        Movie saved = movieRepository.save(movie);
        log.info("Movie created: id={}, title='{}', directorId={}", saved.getId(), saved.getTitle(), directorId);
        return MovieResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<MovieResponse> getAllMovies(Pageable pageable) {
        return movieRepository.findAll(pageable).map(MovieResponse::from);
    }

    @Transactional(readOnly = true)
    public MovieResponse getMovieById(Long id) {
        return MovieResponse.from(findMovie(id));
    }

    @Transactional
    public MovieResponse updateMovie(Long id, MovieRequest request) {
        Movie movie = findMovie(id);
        copyRequestToMovie(request, movie);
        log.info("Movie updated: id={}, title='{}'", id, movie.getTitle());
        // No save() needed: changes to a loaded entity are written when the transaction commits
        return MovieResponse.from(movie);
    }

    @Transactional
    public void deleteMovie(Long id) {
        movieRepository.delete(findMovie(id));
        log.info("Movie deleted: id={}", id);
    }

    // ---------- Search and filters ----------

    // Watch status is optional: without it, only the title is used
    @Transactional(readOnly = true)
    public Page<MovieResponse> searchMovies(String title, WatchStatus watchStatus, Pageable pageable) {
        log.debug("Searching movies: title contains '{}', watchStatus={}", title, watchStatus);
        Page<Movie> movies = (watchStatus == null)
                ? movieRepository.findByTitleContainingIgnoreCase(title, pageable)
                : movieRepository.findByTitleContainingIgnoreCaseAndWatchStatus(title, watchStatus, pageable);
        return movies.map(MovieResponse::from);
    }

    // Watch status is optional: without it, all movies of the director are returned
    @Transactional(readOnly = true)
    public List<MovieResponse> getDirectorMovies(Long directorId, WatchStatus watchStatus) {
        if (!directorRepository.existsById(directorId)) {
            throw new ResourceNotFoundException("Director", directorId);
        }

        List<Movie> movies = (watchStatus == null)
                ? movieRepository.findByDirectorId(directorId)
                : movieRepository.findByDirectorIdAndWatchStatus(directorId, watchStatus);
        return toResponses(movies);
    }

    // Movies rated at least minRating, best rated first
    @Transactional(readOnly = true)
    public List<MovieResponse> getTopRatedMovies(int minRating) {
        return toResponses(movieRepository.findTopRated(minRating, HIGHEST_RATING_FIRST));
    }

    @Transactional(readOnly = true)
    public List<MovieResponse> getMoviesByGenreName(String genreName) {
        return toResponses(movieRepository.findByGenreName(genreName));
    }

    // ---------- Genres and poster ----------

    // Replaces the movie's genres with the given ones
    @Transactional
    public MovieResponse assignGenres(Long movieId, Set<Long> genreIds) {
        Movie movie = findMovie(movieId);

        List<Genre> genres = genreRepository.findAllById(genreIds);
        if (genres.size() != genreIds.size()) {
            throw new ResourceNotFoundException("error.notFound.genres",
                    "One or more genres were not found: " + genreIds, genreIds.toString());
        }

        movie.setGenres(new HashSet<>(genres));
        log.info("Genres assigned to movie: id={}, genreIds={}", movieId, genreIds);
        return MovieResponse.from(movie);
    }

    // Saves the poster image on disk and remembers its path in the database
    @Transactional
    public MovieResponse uploadPoster(Long movieId, MultipartFile file) {
        Movie movie = findMovie(movieId);
        requireImage(file);
        movie.setPosterPath(fileStorageService.store(file));
        log.info("Poster uploaded for movie: id={}, size={} bytes", movieId, file.getSize());
        return MovieResponse.from(movie);
    }

    // ---------- Helpers ----------

    private Movie findMovie(Long id) {
        return movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movie", id));
    }

    // Only image files (image/png, image/jpeg, ...) are accepted as posters
    private void requireImage(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new InvalidFileException("error.file.notImage", "Poster must be an image file");
        }
    }

    private void copyRequestToMovie(MovieRequest request, Movie movie) {
        movie.setTitle(request.title());
        movie.setDescription(request.description());
        movie.setReleaseYear(request.releaseYear());
        movie.setRating(request.rating());
        movie.setWatchStatus(request.watchStatus());
    }

    private List<MovieResponse> toResponses(List<Movie> movies) {
        return movies.stream()
                .map(MovieResponse::from)
                .toList();
    }
}
