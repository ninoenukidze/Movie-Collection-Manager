package com.moviecollection.logging;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs first for every request (before Spring Security):
 * <ol>
 *   <li>gives the request an id (or reuses a safe {@code X-Request-Id} sent by the client), puts it in the MDC so
 *       every log line written while handling the request carries it, and returns it in the response header;</li>
 *   <li>after the request is finished, logs one summary line: method, path, status code and duration.</li>
 * </ol>
 * Only the path is logged - no query string, headers or body - so credentials can never end up in the log.
 */
@Component
// Right after Spring Boot's character-encoding filter, before Spring Security
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestLoggingFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String MDC_REQUEST_ID = "requestId";
    public static final String MDC_USER = "user";

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    // A client-supplied id is reused only if it is short and harmless
    private static final Pattern SAFE_REQUEST_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = resolveRequestId(request);
        MDC.put(MDC_REQUEST_ID, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        long start = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - start) / 1_000_000;
            logCompletedRequest(request, response.getStatus(), durationMs);
            // Threads are reused for other requests, so the MDC must be cleared
            MDC.remove(MDC_REQUEST_ID);
            MDC.remove(MDC_USER);
        }
    }

    private void logCompletedRequest(HttpServletRequest request, int status, long durationMs) {
        String method = request.getMethod();
        String path = request.getRequestURI();

        if (!path.startsWith("/api/")) {
            // Swagger UI files, H2 console, static pages: only interesting while debugging
            log.debug("{} {} -> {} ({} ms)", method, path, status, durationMs);
        } else if (status >= 500) {
            log.error("{} {} -> {} ({} ms)", method, path, status, durationMs);
        } else if (status >= 400) {
            log.warn("{} {} -> {} ({} ms)", method, path, status, durationMs);
        } else {
            log.info("{} {} -> {} ({} ms)", method, path, status, durationMs);
        }
    }

    private static String resolveRequestId(HttpServletRequest request) {
        String fromClient = request.getHeader(REQUEST_ID_HEADER);
        if (fromClient != null && SAFE_REQUEST_ID.matcher(fromClient).matches()) {
            return fromClient;
        }
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
