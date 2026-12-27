package com.moviecollection.controller;

import java.util.Locale;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.moviecollection.config.OpenApiConfig;
import com.moviecollection.dto.RegisterRequest;
import com.moviecollection.dto.RegisterResponse;
import com.moviecollection.dto.UserProfileResponse;
import com.moviecollection.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Authentication")
public class AuthController {

    private final UserService userService;
    private final MessageSource messageSource;

    public AuthController(UserService userService, MessageSource messageSource) {
        this.userService = userService;
        this.messageSource = messageSource;
    }

    // Public: anyone can create an account, then use it with HTTP Basic
    @PostMapping(value = "/api/auth/register",
            consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new user",
            description = "Public. Creates an account with the USER role; the password is stored as a BCrypt hash. "
                    + "Returns a localized success message and the new account, or 409 if the username is taken.")
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request,
                                     @Parameter(hidden = true) Locale locale) {
        UserProfileResponse user = userService.register(request);
        // Spring passes the request's language (resolved by ApiLocaleResolver) as the Locale parameter
        String message = messageSource.getMessage("auth.registered", new Object[] {user.username()}, locale);
        return new RegisterResponse(message, user);
    }

    // Protected: returns the account that sent the request (taken from the HTTP Basic credentials)
    @GetMapping(value = "/api/profile", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get the signed-in user's profile", description = "Requires authentication.")
    @SecurityRequirement(name = OpenApiConfig.BASIC_AUTH)
    public UserProfileResponse getProfile(@Parameter(hidden = true) @AuthenticationPrincipal UserDetails currentUser) {
        return userService.getProfile(currentUser.getUsername());
    }
}
