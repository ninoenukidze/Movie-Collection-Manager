package com.moviecollection.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.moviecollection.entity.Director;
import com.moviecollection.entity.Genre;
import com.moviecollection.entity.Movie;
import com.moviecollection.entity.WatchStatus;

// Runs the real queries against an in-memory H2 database
@DataJpaTest
class MovieRepositoryTest {

    private final MovieRepository movieRepository;
    private final DirectorRepository directorRepository;
    private final GenreRepository genreRepository;
    private final TestEntityManager entityManager;

    private Long nolanId;
    private Long dramaId;

    @Autowired
    MovieRepositoryTest(MovieRepository movieRepository,
                        DirectorRepository directorRepository,
                        GenreRepository genreRepository,
                        TestEntityManager entityManager) {
        this.movieRepository = movieRepository;
        this.directorRepository = directorRepository;
        this.genreRepository = genreRepository;
        this.entityManager = entityManager;
    }

    @BeforeEach
    void setUp() {
        Director nolan = directorRepository.save(director("Christopher Nolan"));
        Director villeneuve = directorRepository.save(director("Denis Villeneuve"));
        Genre sciFi = genreRepository.save(genre("Sci-Fi"));
        Genre drama = genreRepository.save(genre("Drama"));

        movieRepository.save(movie(nolan, "Inception", 9, WatchStatus.WATCHED, sciFi));
        movieRepository.save(movie(nolan, "Interstellar", 9, WatchStatus.WATCHING, sciFi, drama));
        movieRepository.save(movie(nolan, "Tenet", 7, WatchStatus.WANT_TO_WATCH));
        movieRepository.save(movie(villeneuve, "Dune", null, WatchStatus.WANT_TO_WATCH, sciFi));
        movieRepository.save(movie(villeneuve, "Incendies", 8, WatchStatus.WATCHED, drama));
        nolanId = nolan.getId();
        dramaId = drama.getId();

        // Write everything to the database and forget cached entities, so the queries really hit the database
        entityManager.flush();
        entityManager.clear();
    }

    // ---------- Method-name queries ----------

    @Test
    void findByTitleContainingIgnoreCase_returnsMatchingMoviesPageByPage() {
        Page<Movie> firstPage = movieRepository.findByTitleContainingIgnoreCase(
                "IN", PageRequest.of(0, 2, Sort.by("title")));

        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.getContent()).extracting(Movie::getTitle).containsExactly("Incendies", "Inception");
    }

    @Test
    void findByTitleContainingIgnoreCaseAndWatchStatus_returnsOnlyMoviesWithThatStatus() {
        Page<Movie> page = movieRepository.findByTitleContainingIgnoreCaseAndWatchStatus(
                "in", WatchStatus.WATCHED, PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(Movie::getTitle).containsExactlyInAnyOrder("Inception", "Incendies");
    }

    @Test
    void findByDirectorId_returnsAllMoviesOfDirector() {
        List<Movie> movies = movieRepository.findByDirectorId(nolanId);

        assertThat(movies).extracting(Movie::getTitle)
                .containsExactlyInAnyOrder("Inception", "Interstellar", "Tenet");
    }

    @Test
    void findByDirectorIdAndWatchStatus_returnsMoviesOfDirectorWithThatStatus() {
        List<Movie> movies = movieRepository.findByDirectorIdAndWatchStatus(nolanId, WatchStatus.WATCHING);

        assertThat(movies).extracting(Movie::getTitle).containsExactly("Interstellar");
    }

    // ---------- Custom @Query methods ----------

    @Test
    void findTopRated_returnsMoviesRatedHighEnough_bestFirstThenByTitle() {
        Sort bestRatedFirst = Sort.by(Sort.Direction.DESC, "rating").and(Sort.by("title"));

        List<Movie> movies = movieRepository.findTopRated(8, bestRatedFirst);

        // "Tenet" (7) is rated too low and "Dune" is not rated yet
        assertThat(movies).extracting(Movie::getTitle).containsExactly("Inception", "Interstellar", "Incendies");
    }

    @Test
    void findByGenreName_returnsMoviesWithThatGenre_ignoringCase() {
        List<Movie> movies = movieRepository.findByGenreName("SCI-FI");

        assertThat(movies).extracting(Movie::getTitle).containsExactlyInAnyOrder("Inception", "Interstellar", "Dune");
    }

    @Test
    void findByGenreName_returnsEmptyListForUnknownGenre() {
        assertThat(movieRepository.findByGenreName("Horror")).isEmpty();
    }

    // ---------- Sorting and relationships ----------

    @Test
    void findAll_withUnknownSortField_throwsPropertyReferenceException() {
        PageRequest sortedByUnknownField = PageRequest.of(0, 10, Sort.by("unknownField"));

        assertThatThrownBy(() -> movieRepository.findAll(sortedByUnknownField))
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void deletingDirector_alsoDeletesTheirMovies() {
        directorRepository.delete(directorRepository.findById(nolanId).orElseThrow());
        entityManager.flush();

        assertThat(movieRepository.findAll()).extracting(Movie::getTitle).containsExactlyInAnyOrder("Dune", "Incendies");
        assertThat(genreRepository.count()).isEqualTo(2);
    }

    // ---------- Test data helpers ----------

    @Test
    void findByGenresId_returnsMoviesThatHaveTheGenre() {
        List<Movie> movies = movieRepository.findByGenresId(dramaId);

        assertThat(movies).extracting(Movie::getTitle).containsExactlyInAnyOrder("Interstellar", "Incendies");
    }

    private static Director director(String name) {
        Director director = new Director();
        director.setName(name);
        return director;
    }

    private static Genre genre(String name) {
        Genre genre = new Genre();
        genre.setName(name);
        return genre;
    }

    private static Movie movie(Director director, String title, Integer rating, WatchStatus watchStatus,
                               Genre... genres) {
        Movie movie = new Movie();
        movie.setDirector(director);
        movie.setTitle(title);
        movie.setReleaseYear(2010);
        movie.setRating(rating);
        movie.setWatchStatus(watchStatus);
        movie.setGenres(new HashSet<>(List.of(genres)));
        return movie;
    }
}
