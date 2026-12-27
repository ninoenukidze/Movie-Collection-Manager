package com.moviecollection.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import com.moviecollection.config.I18nConfig;
import com.moviecollection.config.SecurityConfig;
import com.moviecollection.dto.GenreResponse;
import com.moviecollection.dto.MovieRequest;
import com.moviecollection.dto.MovieResponse;
import com.moviecollection.entity.WatchStatus;
import com.moviecollection.exception.InvalidFileException;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.service.MovieService;

// Uses the real SecurityConfig and I18nConfig; tests run as a signed-in user unless marked @WithAnonymousUser.
// The default language is switched to English here so the assertions can stay in English;
// Georgian (the real default) is covered by LocalizationIntegrationTest.
@WebMvcTest(MovieController.class)
@Import({SecurityConfig.class, I18nConfig.class})
@TestPropertySource(properties = "app.i18n.default-locale=en")
@WithMockUser(username = "tester")
class MovieControllerTest {

    private static final MovieResponse MOVIE = new MovieResponse(
            10L, "Inception", "A thief who steals secrets through dreams", 2010, 9, WatchStatus.WATCHED,
            null, 1L, List.of(new GenreResponse(1L, "Sci-Fi")));

    @MockitoBean
    private MovieService movieService;

    private final MockMvc mockMvc;

    @Autowired
    MovieControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    // ---------- Create / read / update / delete ----------

    @Test
    void getAllMovies_usesDefaultPaginationSortedByTitle() throws Exception {
        Pageable expected = PageRequest.of(0, 10, Sort.by("title"));
        when(movieService.getAllMovies(expected)).thenReturn(new PageImpl<>(List.of(MOVIE), expected, 1));

        mockMvc.perform(get("/api/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Inception"))
                .andExpect(jsonPath("$.content[0].genres[0].name").value("Sci-Fi"))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void getAllMovies_usesSortFromRequest() throws Exception {
        Pageable expected = PageRequest.of(0, 3, Sort.by(Sort.Direction.DESC, "releaseYear"));
        when(movieService.getAllMovies(expected)).thenReturn(new PageImpl<>(List.of(MOVIE), expected, 1));

        mockMvc.perform(get("/api/movies").param("size", "3").param("sort", "releaseYear,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(3));
    }

    @Test
    void getMovieById_returnsMovie() throws Exception {
        when(movieService.getMovieById(10L)).thenReturn(MOVIE);

        mockMvc.perform(get("/api/movies/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.title").value("Inception"))
                .andExpect(jsonPath("$.description").value("A thief who steals secrets through dreams"))
                .andExpect(jsonPath("$.releaseYear").value(2010))
                .andExpect(jsonPath("$.rating").value(9))
                .andExpect(jsonPath("$.watchStatus").value("WATCHED"))
                .andExpect(jsonPath("$.directorId").value(1))
                .andExpect(jsonPath("$.genres[0].id").value(1));
    }

    @Test
    void getMovieById_returns404WhenMovieMissing() throws Exception {
        when(movieService.getMovieById(99L)).thenThrow(new ResourceNotFoundException("Movie", 99L));

        mockMvc.perform(get("/api/movies/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Movie not found with id 99"));
    }

    @Test
    void updateMovie_returnsUpdatedMovie() throws Exception {
        MovieRequest request = new MovieRequest(
                "Inception", "A thief who steals secrets through dreams", 2010, 9, WatchStatus.WATCHED);
        when(movieService.updateMovie(10L, request)).thenReturn(MOVIE);

        mockMvc.perform(put("/api/movies/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Inception",
                                  "description": "A thief who steals secrets through dreams",
                                  "releaseYear": 2010,
                                  "rating": 9,
                                  "watchStatus": "WATCHED"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Inception"));
    }

    @Test
    void updateMovie_returns400WhenTitleIsBlank() throws Exception {
        mockMvc.perform(put("/api/movies/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "", "releaseYear": 2010, "watchStatus": "WATCHED" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("Movie title is required"));

        verifyNoInteractions(movieService);
    }

    @Test
    void updateMovie_returns400WhenRatingIsAboveTen() throws Exception {
        mockMvc.perform(put("/api/movies/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Inception", "releaseYear": 2010, "rating": 11, "watchStatus": "WATCHED" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.rating").value("Rating must be between 1 and 10"));

        verifyNoInteractions(movieService);
    }

    @Test
    void updateMovie_returns400WhenReleaseYearIsTooEarly() throws Exception {
        mockMvc.perform(put("/api/movies/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Inception", "releaseYear": 1500, "watchStatus": "WATCHED" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.releaseYear").value("Release year must be 1888 or later"));

        verifyNoInteractions(movieService);
    }

    @Test
    void deleteMovie_returns204() throws Exception {
        mockMvc.perform(delete("/api/movies/10"))
                .andExpect(status().isNoContent());

        verify(movieService).deleteMovie(10L);
    }

    // ---------- Search and filters ----------

    @Test
    void searchMovies_passesTitleWatchStatusAndPaging() throws Exception {
        Pageable expected = PageRequest.of(0, 5, Sort.by("title"));
        when(movieService.searchMovies("incep", WatchStatus.WATCHED, expected))
                .thenReturn(new PageImpl<>(List.of(MOVIE), expected, 1));

        mockMvc.perform(get("/api/movies/search")
                        .param("title", "incep")
                        .param("watchStatus", "WATCHED")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Inception"));
    }

    @Test
    void searchMovies_withoutWatchStatus_passesNoStatus() throws Exception {
        Pageable expected = PageRequest.of(0, 10, Sort.by("title"));
        when(movieService.searchMovies("incep", null, expected))
                .thenReturn(new PageImpl<>(List.of(MOVIE), expected, 1));

        mockMvc.perform(get("/api/movies/search").param("title", "incep"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Inception"));
    }

    @Test
    void searchMovies_returns400WhenTitleIsMissing() throws Exception {
        mockMvc.perform(get("/api/movies/search"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(movieService);
    }

    @Test
    void getTopRatedMovies_usesMinRatingEightByDefault() throws Exception {
        when(movieService.getTopRatedMovies(8)).thenReturn(List.of(MOVIE));

        mockMvc.perform(get("/api/movies/top-rated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Inception"));
    }

    @Test
    void getTopRatedMovies_passesMinRatingToService() throws Exception {
        when(movieService.getTopRatedMovies(9)).thenReturn(List.of(MOVIE));

        mockMvc.perform(get("/api/movies/top-rated").param("minRating", "9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rating").value(9));
    }

    @Test
    void getMoviesByGenre_passesGenreNameToService() throws Exception {
        when(movieService.getMoviesByGenreName("Sci-Fi")).thenReturn(List.of(MOVIE));

        mockMvc.perform(get("/api/movies/by-genre").param("name", "Sci-Fi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Inception"));
    }

    // ---------- Genres and poster ----------

    @Test
    void assignGenres_returnsMovieWithGenres() throws Exception {
        when(movieService.assignGenres(10L, Set.of(1L, 2L))).thenReturn(MOVIE);

        mockMvc.perform(put("/api/movies/10/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "genreIds": [1, 2] }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.genres[0].name").value("Sci-Fi"));
    }

    @Test
    void assignGenres_returns400WhenGenreIdsAreEmpty() throws Exception {
        mockMvc.perform(put("/api/movies/10/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "genreIds": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.genreIds").value("At least one genre id is required"));

        verifyNoInteractions(movieService);
    }

    @Test
    void uploadPoster_returnsMovieWithPosterPath() throws Exception {
        MovieResponse withPoster = new MovieResponse(10L, "Inception", null, 2010, 9, WatchStatus.WATCHED,
                "uploads/abc_poster.png", 1L, List.of());
        when(movieService.uploadPoster(eq(10L), any(MultipartFile.class))).thenReturn(withPoster);

        mockMvc.perform(multipart("/api/movies/10/poster").file(posterFile()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posterPath").value("uploads/abc_poster.png"));
    }

    @Test
    void uploadPoster_returns400ForInvalidFile() throws Exception {
        when(movieService.uploadPoster(eq(10L), any(MultipartFile.class)))
                .thenThrow(new InvalidFileException("error.file.notImage", "Poster must be an image file"));

        mockMvc.perform(multipart("/api/movies/10/poster").file(posterFile()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Poster must be an image file"));
    }

    @Test
    void uploadPoster_returns413WhenFileIsTooLarge() throws Exception {
        when(movieService.uploadPoster(eq(10L), any(MultipartFile.class)))
                .thenThrow(new MaxUploadSizeExceededException(10L));

        mockMvc.perform(multipart("/api/movies/10/poster").file(posterFile()))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.detail").value("File is too large"));
    }

    @Test
    void uploadPoster_returns400WhenFileIsMissing() throws Exception {
        mockMvc.perform(multipart("/api/movies/10/poster"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(movieService);
    }

    private static MockMultipartFile posterFile() {
        return new MockMultipartFile("file", "poster.png", "image/png", "png".getBytes());
    }

    // ---------- Security ----------

    @Test
    @WithAnonymousUser
    void getMovieById_isPublic() throws Exception {
        when(movieService.getMovieById(10L)).thenReturn(MOVIE);

        mockMvc.perform(get("/api/movies/10"))
                .andExpect(status().isOk());
    }

    @Test
    @WithAnonymousUser
    void updateMovie_returns401WhenNotAuthenticated() throws Exception {
        mockMvc.perform(put("/api/movies/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Inception", "releaseYear": 2010, "watchStatus": "WATCHED" }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(movieService);
    }

    @Test
    @WithAnonymousUser
    void uploadPoster_returns401WhenNotAuthenticated() throws Exception {
        mockMvc.perform(multipart("/api/movies/10/poster").file(posterFile()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(movieService);
    }

    @Test
    void updateMovie_returns400WhenBodyIsNotValidJson() throws Exception {
        mockMvc.perform(put("/api/movies/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body is missing or is not valid JSON"));

        verifyNoInteractions(movieService);
    }

    @Test
    void searchMovies_returns405ForUnsupportedMethod() throws Exception {
        mockMvc.perform(post("/api/movies/search"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }
}
