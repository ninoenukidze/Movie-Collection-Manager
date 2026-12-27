package com.moviecollection.logging;

import java.io.IOException;

import org.slf4j.MDC;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Puts the signed-in username into the MDC, so log lines show who made the request ({@code [user:admin]}).
 * <p>
 * Added to the Spring Security filter chain right after HTTP Basic authentication (see SecurityConfig), so it
 * is deliberately <b>not</b> a Spring bean (a bean would also be registered as a second, plain servlet filter).
 * {@link RequestLoggingFilter} removes the value when the request is finished.
 */
public class MdcUserFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            MDC.put(RequestLoggingFilter.MDC_USER, authentication.getName());
        }
        chain.doFilter(request, response);
    }
}
