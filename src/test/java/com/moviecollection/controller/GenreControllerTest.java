package com.moviecollection.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.moviecollection.config.I18nConfig;
import com.moviecollection.config.SecurityConfig;
import com.moviecollection.dto.GenreRequest;
import com.moviecollection.dto.GenreResponse;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.service.GenreService;

// Uses the real SecurityConfig and I18nConfig; tests run as a signed-in user unless marked @WithAnonymousUser.
// The default language is switched to English here so the assertions can stay in English;
// Georgian (the real default) is covered by LocalizationIntegrationTest.
@WebMvcTest(GenreController.class)
@Import({SecurityConfig.class, I18nConfig.class})
@TestPropertySource(properties = "app.i18n.default-locale=en")
@WithMockUser(username = "tester")
class GenreControllerTest {

    @MockitoBean
    private GenreService genreService;

    private final MockMvc mockMvc;

    @Autowired
    GenreControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void createGenre_returns201WithCreatedGenre() throws Exception {
        when(genreService.createGenre(new GenreRequest("Sci-Fi"))).thenReturn(new GenreResponse(1L, "Sci-Fi"));

        mockMvc.perform(post("/api/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Sci-Fi" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Sci-Fi"));
    }

    @Test
    void createGenre_returns400WhenNameIsBlank() throws Exception {
        mockMvc.perform(post("/api/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Genre name is required"));

        verifyNoInteractions(genreService);
    }

    @Test
    void getAllGenres_returnsGenres() throws Exception {
        when(genreService.getAllGenres()).thenReturn(List.of(
                new GenreResponse(1L, "Drama"),
                new GenreResponse(2L, "Sci-Fi")));

        mockMvc.perform(get("/api/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].name").value("Sci-Fi"));
    }

    @Test
    @WithAnonymousUser
    void getGenreById_isPublic() throws Exception {
        when(genreService.getGenreById(1L)).thenReturn(new GenreResponse(1L, "Drama"));

        mockMvc.perform(get("/api/genres/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Drama"));
    }

    @Test
    void getGenreById_returns404WhenGenreMissing() throws Exception {
        when(genreService.getGenreById(99L)).thenThrow(new ResourceNotFoundException("Genre", 99L));

        mockMvc.perform(get("/api/genres/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Genre not found with id 99"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void updateGenre_returnsUpdatedGenre() throws Exception {
        when(genreService.updateGenre(1L, new GenreRequest("Drama"))).thenReturn(new GenreResponse(1L, "Drama"));

        mockMvc.perform(put("/api/genres/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Drama" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Drama"));
    }

    @Test
    void deleteGenre_returns204() throws Exception {
        mockMvc.perform(delete("/api/genres/1"))
                .andExpect(status().isNoContent());

        verify(genreService).deleteGenre(1L);
    }

    @Test
    @WithAnonymousUser
    void createGenre_returns401WhenNotAuthenticated() throws Exception {
        mockMvc.perform(post("/api/genres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Sci-Fi" }
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(genreService);
    }

    @Test
    @WithAnonymousUser
    void deleteGenre_returns401WhenNotAuthenticated() throws Exception {
        mockMvc.perform(delete("/api/genres/1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(genreService);
    }
}
