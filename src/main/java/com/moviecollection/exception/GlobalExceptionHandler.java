package com.moviecollection.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.LocaleResolver;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Centralized exception handling for the whole API.
 * <p>
 * Every error is returned as an RFC 9457 "problem detail" JSON object in the client's language
 * (Georgian by default, English with {@code Accept-Language: en} or {@code ?lang=en}):
 * <pre>
 * {
 *   "type": "about:blank",
 *   "title": "ვერ მოიძებნა",
 *   "status": 404,
 *   "detail": "ფილმი id-ით 99 ვერ მოიძებნა",
 *   "instance": "/api/movies/99",
 *   "timestamp": "2026-12-27T10:30:00Z"
 * }
 * </pre>
 * <b>Logging:</b> client errors (4xx) are logged at WARN as one line, in English, without request bodies or
 * submitted field values (they could contain passwords). Unexpected errors (5xx) are logged at ERROR with the
 * stack trace, which also puts them in the separate error log file.
 * <p>
 * The language is taken from the request with the {@link LocaleResolver} - not from LocaleContextHolder - because
 * 401/403 errors are raised by Spring Security before Spring MVC has set up the request's locale.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    public GlobalExceptionHandler(MessageSource messageSource, LocaleResolver localeResolver) {
        this.messageSource = messageSource;
        this.localeResolver = localeResolver;
    }

    // ---------- 404 Not Found ----------

    // The requested director/movie/genre/user does not exist
    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.NOT_FOUND, ex.getMessage());
        return problem(request, HttpStatus.NOT_FOUND, localized(ex, request));
    }

    // ---------- 400 Bad Request ----------

    // @Valid failed; lists every invalid field with its (already translated) message
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail handleValidationErrors(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        // Only the names of the invalid fields are logged, never the submitted values
        logClientError(request, HttpStatus.BAD_REQUEST, "Validation failed for fields " + fieldErrors.keySet());

        ProblemDetail problem = problem(request, HttpStatus.BAD_REQUEST, message("error.validation", request));
        problem.setProperty("errors", fieldErrors);
        return problem;
    }

    // Empty upload or a file that is not an image
    @ExceptionHandler(InvalidFileException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail handleInvalidFile(InvalidFileException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.BAD_REQUEST, ex.getMessage());
        return problem(request, HttpStatus.BAD_REQUEST, localized(ex, request));
    }

    // Sorting by a field that does not exist, e.g. ?sort=unknown
    @ExceptionHandler(PropertyReferenceException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail handleUnknownSortField(PropertyReferenceException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.BAD_REQUEST, "Unknown sort field '" + ex.getPropertyName() + "'");
        return problem(request, HttpStatus.BAD_REQUEST, message("error.sort.invalid", request, ex.getPropertyName()));
    }

    // A path/query value has the wrong type, e.g. /api/movies/abc or ?watchStatus=WRONG
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.BAD_REQUEST, "Invalid value for parameter '" + ex.getName() + "'");
        return problem(request, HttpStatus.BAD_REQUEST,
                message("error.typeMismatch", request, String.valueOf(ex.getValue()), ex.getName()));
    }

    // The request body is missing or is not valid JSON (or has e.g. an unknown watchStatus value)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ProblemDetail handleUnreadableBody(HttpMessageNotReadableException ex, HttpServletRequest request) {
        // The body itself is not logged
        logClientError(request, HttpStatus.BAD_REQUEST, "Request body is missing or is not valid JSON");
        return problem(request, HttpStatus.BAD_REQUEST, message("error.body.unreadable", request));
    }

    // ---------- 401 / 403 (thrown by Spring Security, forwarded here from SecurityConfig) ----------

    // No credentials, or wrong username/password (failed logins are also logged by AuthenticationEventLogger)
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ProblemDetail handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.UNAUTHORIZED, "Authentication required (" + ex.getClass().getSimpleName() + ")");
        return problem(request, HttpStatus.UNAUTHORIZED, message("error.auth.required", request));
    }

    // Signed in, but not allowed to perform this action
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.FORBIDDEN, "Access denied");
        return problem(request, HttpStatus.FORBIDDEN, message("error.access.denied", request));
    }

    // ---------- 409 Conflict ----------

    // E.g. registering a username that already exists
    @ExceptionHandler(DuplicateResourceException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail handleDuplicate(DuplicateResourceException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.CONFLICT, ex.getMessage());
        return problem(request, HttpStatus.CONFLICT, localized(ex, request));
    }

    // A database constraint was violated (e.g. the same username inserted twice at the same moment)
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        // Only the cause type: the full database message can contain SQL and submitted values
        logClientError(request, HttpStatus.CONFLICT,
                "Database constraint violated (" + ex.getMostSpecificCause().getClass().getSimpleName() + ")");
        return problem(request, HttpStatus.CONFLICT, message("error.conflict", request));
    }

    // ---------- 413 Content Too Large ----------

    // Uploaded file is bigger than spring.servlet.multipart.max-file-size
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
    public ProblemDetail handleFileTooLarge(MaxUploadSizeExceededException ex, HttpServletRequest request) {
        logClientError(request, HttpStatus.CONTENT_TOO_LARGE, "Uploaded file is too large");
        return problem(request, HttpStatus.CONTENT_TOO_LARGE, message("error.file.tooLarge", request));
    }

    // ---------- Everything else ----------

    /*
     * Spring MVC's own exceptions (405 method not allowed, 404 unknown URL, 400 missing request parameter,
     * 415 unsupported content type, ...) implement ErrorResponse and already know their status code. Their
     * detail text is translated with the message codes "problemDetail.<exception class>" in messages*.properties.
     * Any other exception is an unexpected server error (500): logged with its stack trace, never sent to the client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleOtherExceptions(Exception ex, HttpServletRequest request) {
        Locale locale = localeResolver.resolveLocale(request);

        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            logClientError(request, status, ex.getClass().getSimpleName());

            ProblemDetail body = errorResponse.updateAndGetBody(messageSource, locale);
            body.setTitle(title(status, body.getTitle(), locale));
            body.setProperty("timestamp", Instant.now());
            return ResponseEntity.status(status).headers(errorResponse.getHeaders()).body(body);
        }

        log.error("Unexpected error while handling {} {}", request.getMethod(), request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(problem(request, HttpStatus.INTERNAL_SERVER_ERROR, message("error.unexpected", request)));
    }

    // ---------- Helpers ----------

    // Builds the JSON error body: status, translated title and detail, and a timestamp
    private ProblemDetail problem(HttpServletRequest request, HttpStatus status, String detail) {
        Locale locale = localeResolver.resolveLocale(request);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title(status, status.getReasonPhrase(), locale));
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    // Title by status code, e.g. error.title.404 = "ვერ მოიძებნა" / "Not Found"
    private String title(HttpStatusCode status, String defaultTitle, Locale locale) {
        return messageSource.getMessage("error.title." + status.value(), null, defaultTitle, locale);
    }

    // Translates a message key from messages*.properties into the request's language
    private String message(String key, HttpServletRequest request, Object... args) {
        return messageSource.getMessage(key, args, localeResolver.resolveLocale(request));
    }

    // Translates one of our own exceptions; falls back to its English text if the key is missing everywhere
    private String localized(LocalizedException ex, HttpServletRequest request) {
        return messageSource.getMessage(ex.getMessageKey(), ex.getMessageArgs(), ex.getMessage(),
                localeResolver.resolveLocale(request));
    }

    private static void logClientError(HttpServletRequest request, HttpStatusCode status, String reason) {
        log.warn("{} {} -> {}: {}", request.getMethod(), request.getRequestURI(), status.value(), reason);
    }
}
