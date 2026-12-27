package com.moviecollection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;

import com.moviecollection.dto.GenreResponse;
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

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private MovieRepository movieRepository;

    @Mock
    private DirectorRepository directorRepository;

    @Mock
    private GenreRepository genreRepository;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private MovieService movieService;

    private final Director nolan = director(1L);

    // ---------- Create / read / update / delete ----------

    @Test
    void createMovie_savesMovieForDirector() {
        when(directorRepository.findById(1L)).thenReturn(Optional.of(nolan));
        when(movieRepository.save(any(Movie.class))).thenAnswer(invocation -> {
            Movie saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        MovieResponse response = movieService.createMovie(1L, movieRequest("Inception", WatchStatus.WATCHED));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Inception");
        assertThat(response.description()).isEqualTo("A thief who steals secrets through dreams");
        assertThat(response.releaseYear()).isEqualTo(2010);
        assertThat(response.rating()).isEqualTo(9);
        assertThat(response.watchStatus()).isEqualTo(WatchStatus.WATCHED);
        assertThat(response.directorId()).isEqualTo(1L);
        assertThat(response.genres()).isEmpty();
    }

    @Test
    void createMovie_throwsWhenDirectorMissing() {
        when(directorRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.createMovie(99L, movieRequest("Inception", WatchStatus.WATCHED)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Director not found with id 99");
        verify(movieRepository, never()).save(any());
    }

    @Test
    void getAllMovies_returnsRequestedPage() {
        Pageable pageable = PageRequest.of(0, 5, Sort.by("releaseYear"));
        when(movieRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(movie(10L, "Inception")), pageable, 1));

        Page<MovieResponse> page = movieService.getAllMovies(pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(MovieResponse::title).containsExactly("Inception");
    }

    @Test
    void getMovieById_returnsMovie() {
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie(10L, "Inception")));

        MovieResponse response = movieService.getMovieById(10L);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.title()).isEqualTo("Inception");
    }

    @Test
    void getMovieById_throwsWhenMovieMissing() {
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.getMovieById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Movie not found with id 99");
    }

    @Test
    void updateMovie_changesAllFields() {
        Movie movie = movie(10L, "Old title");
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie));

        MovieResponse response = movieService.updateMovie(10L, movieRequest("New title", WatchStatus.WATCHING));

        assertThat(movie.getTitle()).isEqualTo("New title");
        assertThat(movie.getDescription()).isEqualTo("A thief who steals secrets through dreams");
        assertThat(movie.getReleaseYear()).isEqualTo(2010);
        assertThat(movie.getRating()).isEqualTo(9);
        assertThat(movie.getWatchStatus()).isEqualTo(WatchStatus.WATCHING);
        assertThat(response.title()).isEqualTo("New title");
    }

    @Test
    void updateMovie_throwsWhenMovieMissing() {
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.updateMovie(99L, movieRequest("Title", WatchStatus.WATCHED)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteMovie_deletesExistingMovie() {
        Movie movie = movie(10L, "Inception");
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie));

        movieService.deleteMovie(10L);

        verify(movieRepository).delete(movie);
    }

    @Test
    void deleteMovie_throwsWhenMovieMissing() {
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.deleteMovie(99L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(movieRepository, never()).delete(any());
    }

    // ---------- Search and filters ----------

    @Test
    void searchMovies_withoutWatchStatus_searchesByTitleOnly() {
        Pageable pageable = PageRequest.of(0, 10);
        when(movieRepository.findByTitleContainingIgnoreCase("incep", pageable))
                .thenReturn(new PageImpl<>(List.of(movie(10L, "Inception")), pageable, 1));

        Page<MovieResponse> page = movieService.searchMovies("incep", null, pageable);

        assertThat(page.getContent()).extracting(MovieResponse::title).containsExactly("Inception");
        verify(movieRepository, never()).findByTitleContainingIgnoreCaseAndWatchStatus(any(), any(), any());
    }

    @Test
    void searchMovies_withWatchStatus_searchesByTitleAndWatchStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        when(movieRepository.findByTitleContainingIgnoreCaseAndWatchStatus("incep", WatchStatus.WATCHED, pageable))
                .thenReturn(new PageImpl<>(List.of(movie(10L, "Inception")), pageable, 1));

        Page<MovieResponse> page = movieService.searchMovies("incep", WatchStatus.WATCHED, pageable);

        assertThat(page.getContent()).extracting(MovieResponse::title).containsExactly("Inception");
        verify(movieRepository, never()).findByTitleContainingIgnoreCase(any(), any());
    }

    @Test
    void getDirectorMovies_withoutWatchStatus_returnsAllMoviesOfDirector() {
        when(directorRepository.existsById(1L)).thenReturn(true);
        when(movieRepository.findByDirectorId(1L)).thenReturn(List.of(movie(10L, "Inception"), movie(11L, "Tenet")));

        List<MovieResponse> movies = movieService.getDirectorMovies(1L, null);

        assertThat(movies).extracting(MovieResponse::title).containsExactly("Inception", "Tenet");
        verify(movieRepository, never()).findByDirectorIdAndWatchStatus(any(), any());
    }

    @Test
    void getDirectorMovies_withWatchStatus_filtersByWatchStatus() {
        when(directorRepository.existsById(1L)).thenReturn(true);
        when(movieRepository.findByDirectorIdAndWatchStatus(1L, WatchStatus.WATCHED))
                .thenReturn(List.of(movie(10L, "Inception")));

        List<MovieResponse> movies = movieService.getDirectorMovies(1L, WatchStatus.WATCHED);

        assertThat(movies).extracting(MovieResponse::title).containsExactly("Inception");
        verify(movieRepository, never()).findByDirectorId(any());
    }

    @Test
    void getDirectorMovies_throwsWhenDirectorMissing() {
        when(directorRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> movieService.getDirectorMovies(99L, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Director not found with id 99");
        verifyNoInteractions(movieRepository);
    }

    @Test
    void getTopRatedMovies_sortsByRatingThenTitle() {
        Sort bestRatedFirst = Sort.by(Sort.Direction.DESC, "rating").and(Sort.by("title"));
        when(movieRepository.findTopRated(8, bestRatedFirst)).thenReturn(List.of(movie(10L, "Inception")));

        List<MovieResponse> movies = movieService.getTopRatedMovies(8);

        assertThat(movies).extracting(MovieResponse::title).containsExactly("Inception");
    }

    @Test
    void getMoviesByGenreName_returnsMatchingMovies() {
        when(movieRepository.findByGenreName("Sci-Fi")).thenReturn(List.of(movie(10L, "Inception")));

        List<MovieResponse> movies = movieService.getMoviesByGenreName("Sci-Fi");

        assertThat(movies).extracting(MovieResponse::title).containsExactly("Inception");
    }

    // ---------- Genres and poster ----------

    @Test
    void assignGenres_replacesGenresOfMovie() {
        Movie movie = movie(10L, "Inception");
        movie.getGenres().add(genre(5L, "Old"));
        Set<Long> genreIds = Set.of(1L, 2L);
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie));
        when(genreRepository.findAllById(genreIds)).thenReturn(List.of(genre(1L, "Sci-Fi"), genre(2L, "Drama")));

        MovieResponse response = movieService.assignGenres(10L, genreIds);

        assertThat(movie.getGenres()).extracting(Genre::getName).containsExactlyInAnyOrder("Sci-Fi", "Drama");
        assertThat(response.genres()).extracting(GenreResponse::name).containsExactlyInAnyOrder("Sci-Fi", "Drama");
    }

    @Test
    void assignGenres_throwsWhenSomeGenreIsMissing() {
        Movie movie = movie(10L, "Inception");
        Set<Long> genreIds = Set.of(1L, 99L);
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie));
        when(genreRepository.findAllById(genreIds)).thenReturn(List.of(genre(1L, "Sci-Fi")));

        assertThatThrownBy(() -> movieService.assignGenres(10L, genreIds))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageStartingWith("One or more genres were not found");
        assertThat(movie.getGenres()).isEmpty();
    }

    @Test
    void assignGenres_throwsWhenMovieMissing() {
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.assignGenres(99L, Set.of(1L)))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(genreRepository);
    }

    @Test
    void uploadPoster_storesImageAndSavesItsPath() {
        Movie movie = movie(10L, "Inception");
        MockMultipartFile image = new MockMultipartFile("file", "poster.png", "image/png", "png".getBytes());
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie));
        when(fileStorageService.store(image)).thenReturn("uploads/abc_poster.png");

        MovieResponse response = movieService.uploadPoster(10L, image);

        assertThat(movie.getPosterPath()).isEqualTo("uploads/abc_poster.png");
        assertThat(response.posterPath()).isEqualTo("uploads/abc_poster.png");
    }

    @Test
    void uploadPoster_rejectsFileThatIsNotAnImage() {
        Movie movie = movie(10L, "Inception");
        MockMultipartFile textFile = new MockMultipartFile("file", "notes.txt", "text/plain", "text".getBytes());
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie));

        assertThatThrownBy(() -> movieService.uploadPoster(10L, textFile))
                .isInstanceOf(InvalidFileException.class)
                .hasMessage("Poster must be an image file");
        assertThat(movie.getPosterPath()).isNull();
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void uploadPoster_rejectsFileWithoutContentType() {
        MockMultipartFile unknownFile = new MockMultipartFile("file", "poster", null, "data".getBytes());
        when(movieRepository.findById(10L)).thenReturn(Optional.of(movie(10L, "Inception")));

        assertThatThrownBy(() -> movieService.uploadPoster(10L, unknownFile))
                .isInstanceOf(InvalidFileException.class)
                .hasMessage("Poster must be an image file");
        verifyNoInteractions(fileStorageService);
    }

    @Test
    void uploadPoster_throwsWhenMovieMissing() {
        MockMultipartFile image = new MockMultipartFile("file", "poster.png", "image/png", "png".getBytes());
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.uploadPoster(99L, image))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(fileStorageService);
    }

    // ---------- Test data helpers ----------

    private static MovieRequest movieRequest(String title, WatchStatus watchStatus) {
        return new MovieRequest(title, "A thief who steals secrets through dreams", 2010, 9, watchStatus);
    }

    private Movie movie(Long id, String title) {
        Movie movie = new Movie();
        movie.setId(id);
        movie.setTitle(title);
        movie.setReleaseYear(2010);
        movie.setWatchStatus(WatchStatus.WANT_TO_WATCH);
        movie.setDirector(nolan);
        return movie;
    }

    private static Director director(Long id) {
        Director director = new Director();
        director.setId(id);
        director.setName("Christopher Nolan");
        return director;
    }

    private static Genre genre(Long id, String name) {
        Genre genre = new Genre();
        genre.setId(id);
        genre.setName(name);
        return genre;
    }
}
