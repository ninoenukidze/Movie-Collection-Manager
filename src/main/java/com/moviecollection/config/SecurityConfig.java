package com.moviecollection.config;

import java.io.IOException;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.LocaleResolver;

import com.moviecollection.logging.MdcUserFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Replaces Spring Boot's default security setup (form login + generated password) with rules for a REST API.
 *
 * <ul>
 *   <li><b>Public:</b> Swagger UI and the OpenAPI document, every GET under /api/directors, /api/movies and
 *       /api/genres, and POST /api/auth/register.</li>
 *   <li><b>Authenticated:</b> /api/profile and every write operation (POST, PUT, DELETE).</li>
 *   <li><b>Authentication:</b> HTTP Basic, checked against the users in the database
 *       ({@code DatabaseUserDetailsService} + {@code BCryptPasswordEncoder}).</li>
 *   <li><b>Stateless:</b> no HTTP session and no HTML login form; the client sends credentials with every request.</li>
 *   <li><b>CSRF disabled:</b> a pure REST API that does not rely on cookies is not exposed to CSRF.</li>
 *   <li><b>Logging:</b> the signed-in user is added to every log line ({@link MdcUserFilter}), and successful and
 *       failed logins are published as events and logged by {@code AuthenticationEventLogger}.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    // Swagger UI and the OpenAPI JSON it reads must stay reachable without signing in
    private static final String[] SWAGGER_PATHS = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    // Read-only catalogue endpoints anyone may call
    private static final String[] PUBLIC_GET_PATHS = {"/api/directors/**", "/api/movies/**", "/api/genres/**"};

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AuthenticationEntryPoint restAuthenticationEntryPoint,
            AccessDeniedHandler restAccessDeniedHandler,
            LogoutSuccessHandler restLogoutSuccessHandler) throws Exception {

        http
                // ---------- Which endpoints need a signed-in user ----------
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(SWAGGER_PATHS).permitAll()
                        .requestMatchers("/error", "/", "/upload.html", "/h2-console/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/status").permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
                        .requestMatchers("/api/profile").authenticated()
                        // Everything else (POST, PUT, DELETE on /api/**) requires authentication
                        .anyRequest().authenticated())

                // ---------- How users authenticate: HTTP Basic, no login page ----------
                .httpBasic(basic -> basic.authenticationEntryPoint(restAuthenticationEntryPoint))
                .formLogin(form -> form.disable())

                // Stateless: no HttpSession is created, so every request must carry its own credentials
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Pure REST API (no cookies / browser forms that rely on a session) -> CSRF protection not needed
                .csrf(csrf -> csrf.disable())

                // Logout: POST /logout clears the security context and answers 200 OK with a localized
                // JSON message instead of redirecting to a login page. (With stateless HTTP Basic, the client
                // "logs out" simply by no longer sending the Authorization header.)
                .logout(logout -> logout.logoutSuccessHandler(restLogoutSuccessHandler))

                // Puts the signed-in username into the logging MDC once HTTP Basic has authenticated the request
                .addFilterAfter(new MdcUserFilter(), BasicAuthenticationFilter.class)

                // 401 / 403 are answered with the same JSON format as every other error
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(restAuthenticationEntryPoint)
                        .accessDeniedHandler(restAccessDeniedHandler))

                // The H2 console is shown inside frames from the same origin
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));

        return http.build();
    }

    // Publishes AuthenticationSuccessEvent / AuthenticationFailure...Event, which AuthenticationEventLogger logs
    @Bean
    public AuthenticationEventPublisher authenticationEventPublisher(ApplicationEventPublisher publisher) {
        return new DefaultAuthenticationEventPublisher(publisher);
    }

    // Answers POST /logout with 200 and {"message": "..."} in the client's language
    @Bean
    public LogoutSuccessHandler restLogoutSuccessHandler(MessageSource messageSource, LocaleResolver localeResolver) {
        return (request, response, authentication) -> {
            log.info("Logout requested");
            Locale locale = localeResolver.resolveLocale(request);
            String message = messageSource.getMessage("auth.loggedOut", null, locale);

            response.setStatus(HttpStatus.OK.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"message\":\"" + message.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}");
        };
    }

    // Passwords are stored and checked as BCrypt hashes
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /*
     * Security errors happen in servlet filters, before a controller runs, so @RestControllerAdvice would
     * normally never see them. These two handlers pass the exception to Spring MVC's HandlerExceptionResolver,
     * which calls GlobalExceptionHandler. That way 401 and 403 responses use the same JSON format as all other
     * errors, and all error handling stays in one place.
     */

    // 401 - no credentials, or wrong username/password
    @Bean
    public AuthenticationEntryPoint restAuthenticationEntryPoint(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        return (request, response, authException) -> {
            // Tells HTTP clients (and browsers) that HTTP Basic credentials are expected
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"Movie Collection Manager\"");
            delegate(resolver, request, response, authException, HttpStatus.UNAUTHORIZED);
        };
    }

    // 403 - signed in, but not allowed to do this
    @Bean
    public AccessDeniedHandler restAccessDeniedHandler(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        return (request, response, accessDeniedException) ->
                delegate(resolver, request, response, accessDeniedException, HttpStatus.FORBIDDEN);
    }

    private static void delegate(HandlerExceptionResolver resolver, HttpServletRequest request,
                                 HttpServletResponse response, Exception exception, HttpStatus fallbackStatus)
            throws IOException {
        if (resolver.resolveException(request, response, null, exception) == null) {
            // Only happens if no @ExceptionHandler matched; still send the correct status code
            response.sendError(fallbackStatus.value(), exception.getMessage());
        }
    }
}
