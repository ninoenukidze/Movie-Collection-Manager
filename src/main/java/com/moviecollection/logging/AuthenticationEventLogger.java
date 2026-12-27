package com.moviecollection.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/**
 * Logs Spring Security's authentication events (published by the AuthenticationEventPublisher in SecurityConfig).
 * <p>
 * Only the username and the reason are logged - never the password. With stateless HTTP Basic every request
 * authenticates again, so successes are logged at DEBUG to keep the log readable; failures are WARN.
 */
@Component
public class AuthenticationEventLogger {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationEventLogger.class);

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        log.debug("Authentication succeeded for user '{}'", event.getAuthentication().getName());
    }

    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent event) {
        // getName() is the username that was tried; the credentials are not touched
        log.warn("Authentication failed for user '{}': {}",
                event.getAuthentication().getName(), event.getException().getClass().getSimpleName());
    }
}
