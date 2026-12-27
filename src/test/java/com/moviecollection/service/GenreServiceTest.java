package com.moviecollection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import com.moviecollection.dto.GenreRequest;
import com.moviecollection.dto.GenreResponse;
import com.moviecollection.entity.Genre;
import com.moviecollection.entity.Movie;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.repository.GenreRepository;
import com.moviecollection.repository.MovieRepository;

@ExtendWith(MockitoExtension.class)
class GenreServiceTest {

    @Mock
    private GenreRepository genreRepository;

    @Mock
    private MovieRepository movieRepository;

    @InjectMocks
    private GenreService genreService;

    @Test
    void createGenre_savesAndReturnsGenre() {
        when(genreRepository.save(any(Genre.class))).thenAnswer(invocation -> {
            Genre saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        GenreResponse response = genreService.createGenre(new GenreRequest("Drama"));

        assertThat(response).isEqualTo(new GenreResponse(1L, "Drama"));
    }

    @Test
    void getAllGenres_returnsGenresSortedByName() {
        when(genreRepository.findAll(Sort.by("name"))).thenReturn(List.of(genre(1L, "Drama"), genre(2L, "Sci-Fi")));

        List<GenreResponse> genres = genreService.getAllGenres();

        assertThat(genres).extracting(GenreResponse::name).containsExactly("Drama", "Sci-Fi");
    }

    @Test
    void updateGenre_changesName() {
        Genre genre = genre(1L, "Drama");
        when(genreRepository.findById(1L)).thenReturn(Optional.of(genre));

        GenreResponse response = genreService.updateGenre(1L, new GenreRequest("Comedy"));

        assertThat(response).isEqualTo(new GenreResponse(1L, "Comedy"));
        assertThat(genre.getName()).isEqualTo("Comedy");
    }

    @Test
    void getGenreById_throwsWhenGenreMissing() {
        when(genreRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> genreService.getGenreById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Genre not found with id 99");
    }

    @Test
    void deleteGenre_removesGenreFromMoviesThenDeletesIt() {
        Genre drama = genre(1L, "Drama");
        Movie movie = new Movie();
        movie.setGenres(new HashSet<>(Set.of(drama)));
        when(genreRepository.findById(1L)).thenReturn(Optional.of(drama));
        when(movieRepository.findByGenresId(1L)).thenReturn(List.of(movie));

        genreService.deleteGenre(1L);

        assertThat(movie.getGenres()).isEmpty();
        verify(genreRepository).delete(drama);
    }

    private static Genre genre(Long id, String name) {
        Genre genre = new Genre();
        genre.setId(id);
        genre.setName(name);
        return genre;
    }
}
