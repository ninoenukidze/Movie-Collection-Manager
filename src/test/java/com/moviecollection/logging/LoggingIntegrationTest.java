package com.moviecollection.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checks what ends up in the log (captured from the console appender of logback-test.xml): CRUD and security
 * events are logged with the request id and the user, and passwords never appear.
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
@ExtendWith(OutputCaptureExtension.class)
class LoggingIntegrationTest {

    private final MockMvc mockMvc;

    @Autowired
    LoggingIntegrationTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void crudOperationIsLoggedWithRequestIdAndUser(CapturedOutput output) throws Exception {
        String requestId = mockMvc.perform(post("/api/genres")
                        .header(HttpHeaders.AUTHORIZATION, basic("admin", "admin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Thriller\" }"))
                .andExpect(status().isCreated())
                .andExpect(header().exists(RequestLoggingFilter.REQUEST_ID_HEADER))
                .andReturn().getResponse().getHeader(RequestLoggingFilter.REQUEST_ID_HEADER);

        assertThat(output)
                .contains("Genre created")
                .contains("[req:" + requestId + "]")
                .contains("[user:admin]")
                .contains("POST /api/genres -> 201")
                .doesNotContain("admin123");
    }

    @Test
    void failedLoginIsLoggedWithoutThePassword(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/genres")
                        .header(HttpHeaders.AUTHORIZATION, basic("admin", "Wr0ng-Pa55"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"name\": \"Thriller\" }"))
                .andExpect(status().isUnauthorized());

        assertThat(output)
                .contains("Authentication failed for user 'admin'")
                .doesNotContain("Wr0ng-Pa55");
    }

    @Test
    void notFoundIsLoggedAsWarning(CapturedOutput output) throws Exception {
        mockMvc.perform(get("/api/directors/424242")).andExpect(status().isNotFound());

        assertThat(output).contains("WARN").contains("GET /api/directors/424242 -> 404: Director not found with id 424242");
    }

    @Test
    void safeClientRequestIdIsReused() throws Exception {
        mockMvc.perform(get("/api/genres").header(RequestLoggingFilter.REQUEST_ID_HEADER, "client-id-42"))
                .andExpect(header().string(RequestLoggingFilter.REQUEST_ID_HEADER, "client-id-42"));
    }

    private static String basic(String username, String password) {
        String credentials = username + ":" + password;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }
}
