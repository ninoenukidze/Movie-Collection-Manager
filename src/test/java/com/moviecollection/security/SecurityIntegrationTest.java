package com.moviecollection.security;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Starts the whole application (real SecurityConfig, real database users created on startup) and checks the
 * security rules end to end with real HTTP Basic headers - no mocked users.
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
class SecurityIntegrationTest {

    private final MockMvc mockMvc;

    @Autowired
    SecurityIntegrationTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    // ---------- Public endpoints ----------

    @Test
    void readEndpoints_arePublic() throws Exception {
        mockMvc.perform(get("/api/genres")).andExpect(status().isOk());
        mockMvc.perform(get("/api/movies")).andExpect(status().isOk());
        mockMvc.perform(get("/api/directors")).andExpect(status().isOk());
    }

    @Test
    void swaggerDocs_arePublicAndDescribeBasicAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.basicAuth.scheme").value("basic"))
                .andExpect(jsonPath("$.paths['/api/directors'].post.security").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/directors'].get.security").doesNotExist());

        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
    }

    // ---------- Write operations need authentication ----------

    @Test
    void writeWithoutCredentials_returns401Json() throws Exception {
        mockMvc.perform(post("/api/genres")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Drama\" }"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Basic")))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").exists());
    }

    @Test
    void writeWithWrongPassword_returns401() throws Exception {
        mockMvc.perform(post("/api/genres")
                        .header(HttpHeaders.AUTHORIZATION, basic("admin", "wrong-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Drama\" }"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void writeWithDatabaseUser_succeeds() throws Exception {
        mockMvc.perform(post("/api/genres")
                        .header(HttpHeaders.AUTHORIZATION, basic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Drama\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Drama"));
    }

    // ---------- Register + profile ----------

    @Test
    void registeredUser_canSignInAndSeeProfile() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"username\": \"alice\", \"password\": \"secret123\" }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.user.username").value("alice"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.user.password").doesNotExist());

        mockMvc.perform(get("/api/profile").header(HttpHeaders.AUTHORIZATION, basic("alice", "secret123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    void registerWithTakenUsername_returns409() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"username\": \"user\", \"password\": \"secret123\" }"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Username 'user' is already taken"));
    }

    @Test
    void registerWithInvalidData_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"username\": \"x\", \"password\": \"123\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void profileWithoutCredentials_returns401() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Error format ----------

    @Test
    void missingMovie_returns404Json() throws Exception {
        mockMvc.perform(get("/api/movies/999999").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Movie not found with id 999999"))
                .andExpect(jsonPath("$.instance").value("/api/movies/999999"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    private static String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
