package com.moviecollection.config;

import java.util.List;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;

/**
 * Swagger / OpenAPI documentation settings.
 * <ul>
 *   <li>Swagger UI: <a href="http://localhost:8080/swagger-ui.html">http://localhost:8080/swagger-ui.html</a></li>
 *   <li>OpenAPI JSON: <a href="http://localhost:8080/v3/api-docs">http://localhost:8080/v3/api-docs</a></li>
 * </ul>
 * The {@code basicAuth} scheme adds an <b>Authorize</b> button to Swagger UI. After entering a username and
 * password there, Swagger UI sends them with every request, so the secured endpoints (marked with a lock)
 * can be tried directly from the page.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Movie Collection Manager API",
                version = "1.0",
                description = """
                        REST API for managing directors, their movies, genres and movie posters.

                        **Authentication:** read-only `GET` endpoints are public. Creating, updating and deleting
                        data, and `/api/profile`, require HTTP Basic authentication. Click **Authorize** and use
                        `admin` / `admin123` or `user` / `user123`, or create your own account with
                        `POST /api/auth/register`.

                        **Languages:** responses (error messages, validation messages, status messages) are in
                        Georgian by default. Send `Accept-Language: en` - or add `?lang=en` - for English. Every
                        operation below has an `Accept-Language` field for this.

                        **Errors** are returned as `application/problem+json` (RFC 9457) with `status`, `title`,
                        `detail`, `instance` and `timestamp`; validation errors also list the invalid fields in `errors`.
                        """),
        tags = {
                @Tag(name = "Authentication", description = "Register an account and view the signed-in user"),
                @Tag(name = "Directors", description = "Directors and the movies they made"),
                @Tag(name = "Movies", description = "Movies: search, filters, genres and poster upload"),
                @Tag(name = "Genres", description = "Genres that can be assigned to movies"),
                @Tag(name = "Status", description = "Service status with a localized message")
        })
@SecurityScheme(
        name = OpenApiConfig.BASIC_AUTH,
        type = SecuritySchemeType.HTTP,
        scheme = "basic",
        description = "Username and password of an account stored in the database")
public class OpenApiConfig {

    // Name used in @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH) on secured operations
    public static final String BASIC_AUTH = "basicAuth";

    // Adds an "Accept-Language" dropdown (ka / en) to every operation in Swagger UI
    @Bean
    public OperationCustomizer acceptLanguageHeader() {
        return (operation, handlerMethod) -> operation.addParametersItem(new HeaderParameter()
                .name("Accept-Language")
                .description("Response language: ka (Georgian, default) or en (English)")
                .required(false)
                .schema(new StringSchema()._enum(List.of("ka", "en"))._default("ka")));
    }
}
