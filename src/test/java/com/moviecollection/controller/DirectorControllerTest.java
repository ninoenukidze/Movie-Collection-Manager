package com.moviecollection.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.core.TypeInformation;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.moviecollection.config.I18nConfig;
import com.moviecollection.config.SecurityConfig;
import com.moviecollection.dto.DirectorRequest;
import com.moviecollection.dto.DirectorResponse;
import com.moviecollection.dto.MovieRequest;
import com.moviecollection.dto.MovieResponse;
import com.moviecollection.entity.Director;
import com.moviecollection.entity.WatchStatus;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.service.DirectorService;
import com.moviecollection.service.MovieService;

// Uses the real SecurityConfig and I18nConfig; tests run as a signed-in user unless marked @WithAnonymousUser.
// The default language is switched to English here so the assertions can stay in English;
// Georgian (the real default) is covered by LocalizationIntegrationTest.
@WebMvcTest(DirectorController.class)
@Import({SecurityConfig.class, I18nConfig.class})
@TestPropertySource(properties = "app.i18n.default-locale=en")
@WithMockUser(username = "tester")
class DirectorControllerTest {

    private static final DirectorResponse DIRECTOR =
            new DirectorResponse(1L, "Christopher Nolan", "UK", LocalDateTime.of(2026, 11, 10, 12, 30, 15));

    private static final MovieResponse MOVIE =
            new MovieResponse(10L, "Inception", null, 2010, 9, WatchStatus.WATCHED, null, 1L, List.of());

    @MockitoBean
    private DirectorService directorService;

    @MockitoBean
    private MovieService movieService;

    private final MockMvc mockMvc;

    @Autowired
    DirectorControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    // ---------- Directors ----------

    @Test
    void createDirector_returns201WithCreatedDirector() throws Exception {
        when(directorService.createDirector(new DirectorRequest("Christopher Nolan", "UK"))).thenReturn(DIRECTOR);

        mockMvc.perform(post("/api/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Christopher Nolan", "country": "UK" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Christopher Nolan"))
                .andExpect(jsonPath("$.country").value("UK"))
                .andExpect(jsonPath("$.createdAt").value("2026-11-10T12:30:15"));
    }

    @Test
    void createDirector_returns400WhenNameIsBlank() throws Exception {
        mockMvc.perform(post("/api/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": " " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").value("Director name is required"));

        verifyNoInteractions(directorService);
    }

    @Test
    void getAllDirectors_usesPageSizeAndSortFromRequest() throws Exception {
        when(directorService.getAllDirectors(any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(DIRECTOR), invocation.getArgument(0), 6));

        mockMvc.perform(get("/api/directors")
                        .param("page", "1")
                        .param("size", "5")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Christopher Nolan"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.totalElements").value(6))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        assertThat(capturedPageable()).isEqualTo(PageRequest.of(1, 5, Sort.by("name")));
    }

    @Test
    void getAllDirectors_usesNewestFirstByDefault() throws Exception {
        when(directorService.getAllDirectors(any(Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(DIRECTOR), invocation.getArgument(0), 1));

        mockMvc.perform(get("/api/directors"))
                .andExpect(status().isOk());

        assertThat(capturedPageable()).isEqualTo(PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Test
    void getAllDirectors_returns400ForUnknownSortField() throws Exception {
        when(directorService.getAllDirectors(any(Pageable.class)))
                .thenThrow(new PropertyReferenceException("unknown", TypeInformation.of(Director.class), List.of()));

        mockMvc.perform(get("/api/directors").param("sort", "unknown"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getDirectorById_returnsDirector() throws Exception {
        when(directorService.getDirectorById(1L)).thenReturn(DIRECTOR);

        mockMvc.perform(get("/api/directors/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Christopher Nolan"));
    }

    @Test
    void getDirectorById_returns404WhenDirectorMissing() throws Exception {
        when(directorService.getDirectorById(99L)).thenThrow(new ResourceNotFoundException("Director", 99L));

        mockMvc.perform(get("/api/directors/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Director not found with id 99"));
    }

    @Test
    void updateDirector_returnsUpdatedDirector() throws Exception {
        DirectorResponse updated = new DirectorResponse(1L, "Denis Villeneuve", null, DIRECTOR.createdAt());
        when(directorService.updateDirector(1L, new DirectorRequest("Denis Villeneuve", null))).thenReturn(updated);

        mockMvc.perform(put("/api/directors/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Denis Villeneuve" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Denis Villeneuve"));
    }

    @Test
    void updateDirector_returns400WhenNameIsTooLong() throws Exception {
        String longName = "a".repeat(101);

        mockMvc.perform(put("/api/directors/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"" + longName + "\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Director name must be at most 100 characters"));

        verifyNoInteractions(directorService);
    }

    @Test
    void deleteDirector_returns204() throws Exception {
        mockMvc.perform(delete("/api/directors/1"))
                .andExpect(status().isNoContent());

        verify(directorService).deleteDirector(1L);
    }

    // ---------- Movies of a director ----------

    @Test
    void createMovie_returns201WithCreatedMovie() throws Exception {
        MovieRequest request = new MovieRequest("Inception", null, 2010, 9, WatchStatus.WATCHED);
        when(movieService.createMovie(1L, request)).thenReturn(MOVIE);

        mockMvc.perform(post("/api/directors/1/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Inception", "releaseYear": 2010, "rating": 9, "watchStatus": "WATCHED" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.directorId").value(1))
                .andExpect(jsonPath("$.releaseYear").value(2010));
    }

    @Test
    void createMovie_returns400WhenWatchStatusIsMissing() throws Exception {
        mockMvc.perform(post("/api/directors/1/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "title": "Inception", "releaseYear": 2010 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.watchStatus")
                        .value("Watch status is required (WANT_TO_WATCH, WATCHING or WATCHED)"));

        verifyNoInteractions(movieService);
    }

    @Test
    void getDirectorMovies_passesWatchStatusFilterToService() throws Exception {
        when(movieService.getDirectorMovies(1L, WatchStatus.WATCHED)).thenReturn(List.of(MOVIE));

        mockMvc.perform(get("/api/directors/1/movies").param("watchStatus", "WATCHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Inception"));
    }

    @Test
    void getDirectorMovies_withoutWatchStatus_passesNoFilter() throws Exception {
        when(movieService.getDirectorMovies(1L, null)).thenReturn(List.of(MOVIE));

        mockMvc.perform(get("/api/directors/1/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getDirectorMovies_returns400ForUnknownWatchStatus() throws Exception {
        mockMvc.perform(get("/api/directors/1/movies").param("watchStatus", "WRONG"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(movieService);
    }

    private Pageable capturedPageable() {
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(directorService).getAllDirectors(pageableCaptor.capture());
        return pageableCaptor.getValue();
    }

    // ---------- Security ----------

    @Test
    @WithAnonymousUser
    void getDirectorById_isPublic() throws Exception {
        when(directorService.getDirectorById(1L)).thenReturn(DIRECTOR);

        mockMvc.perform(get("/api/directors/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Christopher Nolan"));
    }

    @Test
    @WithAnonymousUser
    void createDirector_returns401JsonWhenNotAuthenticated() throws Exception {
        mockMvc.perform(post("/api/directors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Christopher Nolan", "country": "UK" }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("WWW-Authenticate"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"));

        verifyNoInteractions(directorService);
    }

    @Test
    @WithAnonymousUser
    void deleteDirector_returns401WhenNotAuthenticated() throws Exception {
        mockMvc.perform(delete("/api/directors/1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(directorService);
    }

    @Test
    void getDirectorById_returns400WhenIdIsNotANumber() throws Exception {
        mockMvc.perform(get("/api/directors/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid value 'abc' for parameter 'id'"));
    }
}
