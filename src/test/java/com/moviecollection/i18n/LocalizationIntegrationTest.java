package com.moviecollection.i18n;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checks the real language selection end to end: Georgian by default, English via Accept-Language or ?lang=,
 * and Georgian again for unsupported languages - for error, validation and status messages.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:security-test",
        "app.upload.dir=target/test-uploads",
        "app.security.admin.username=admin",
        "app.security.admin.password=admin123",
        "app.security.user.username=user",
        "app.security.user.password=user123"
})
@AutoConfigureMockMvc
class LocalizationIntegrationTest {

    private static final String INVALID_REGISTRATION = "{ \"username\": \"x\", \"password\": \"123\" }";

    private final MockMvc mockMvc;

    @Autowired
    LocalizationIntegrationTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    // ---------- Error responses ----------

    @Test
    void errorIsInGeorgianByDefault() throws Exception {
        mockMvc.perform(get("/api/movies/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("ვერ მოიძებნა"))
                .andExpect(jsonPath("$.detail").value("ფილმი id-ით 999999 ვერ მოიძებნა"));
    }

    @Test
    void errorIsInEnglishWithAcceptLanguageHeader() throws Exception {
        mockMvc.perform(get("/api/movies/999999").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US,en;q=0.9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Movie not found with id 999999"));
    }

    @Test
    void langParameterWinsOverHeader() throws Exception {
        mockMvc.perform(get("/api/movies/999999").param("lang", "en").header(HttpHeaders.ACCEPT_LANGUAGE, "ka"))
                .andExpect(jsonPath("$.detail").value("Movie not found with id 999999"));
    }

    @Test
    void unsupportedLanguageFallsBackToGeorgian() throws Exception {
        mockMvc.perform(get("/api/movies/999999").header(HttpHeaders.ACCEPT_LANGUAGE, "fr"))
                .andExpect(jsonPath("$.detail").value("ფილმი id-ით 999999 ვერ მოიძებნა"));
    }

    @Test
    void securityErrorIsLocalizedToo() throws Exception {
        mockMvc.perform(post("/api/genres").contentType(MediaType.APPLICATION_JSON).content("{ \"name\": \"Drama\" }"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("საჭიროა ავტორიზაცია"));
    }

    // ---------- Validation messages ----------

    @Test
    void validationMessagesAreInGeorgianByDefault() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(INVALID_REGISTRATION))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("მონაცემების ვალიდაცია ვერ მოხერხდა"))
                .andExpect(jsonPath("$.errors.username").value("მომხმარებლის სახელი უნდა შედგებოდეს 3-დან 50 სიმბოლომდე"))
                .andExpect(jsonPath("$.errors.password").value("პაროლი უნდა შედგებოდეს 6-დან 72 სიმბოლომდე"));
    }

    @Test
    void validationMessagesAreInEnglishWhenRequested() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(INVALID_REGISTRATION))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.username").value("Username must be between 3 and 50 characters"))
                .andExpect(jsonPath("$.errors.password").value("Password must be between 6 and 72 characters"));
    }

    // ---------- Status messages ----------

    @Test
    void statusMessageIsInGeorgianByDefault() throws Exception {
        mockMvc.perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.message").value("Movie Collection Manager სერვისი მუშაობს"))
                .andExpect(jsonPath("$.language").value("ka"))
                .andExpect(jsonPath("$.languageName").value("ქართული"));
    }

    @Test
    void statusMessageIsInEnglishWithLangParameter() throws Exception {
        mockMvc.perform(get("/api/status").param("lang", "en"))
                .andExpect(jsonPath("$.message").value("Movie Collection Manager service is running"))
                .andExpect(jsonPath("$.language").value("en"));
    }

    @Test
    void registrationMessageIsLocalized() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"username\": \"giorgi\", \"password\": \"secret123\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("მომხმარებელი „giorgi“ წარმატებით დარეგისტრირდა"));
    }

    @Test
    void logoutMessageIsLocalized() throws Exception {
        mockMvc.perform(post("/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("თქვენ გამოხვედით სისტემიდან"));

        mockMvc.perform(post("/logout").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(jsonPath("$.message").value("You have been logged out"));
    }
}
