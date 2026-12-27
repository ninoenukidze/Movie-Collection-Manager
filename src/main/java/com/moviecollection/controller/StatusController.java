package com.moviecollection.controller;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.moviecollection.dto.StatusResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Status")
public class StatusController {

    private final MessageSource messageSource;
    private final List<String> supportedLanguages;

    public StatusController(MessageSource messageSource,
                            @Value("${app.i18n.supported-locales:ka,en}")
                            String[] supportedLanguages) {
        this.messageSource = messageSource;
        this.supportedLanguages = List.of(supportedLanguages).stream().map(String::trim).toList();
    }

    // Public. Shows that the service is up, in the language the client asked for
    @GetMapping(value = "/api/status", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Service status",
            description = "Public. Returns a localized status message and the language the response was written in. "
                    + "Try `Accept-Language: en` or `?lang=en`; without either the answer is in Georgian.")
    public StatusResponse getStatus(@Parameter(hidden = true) Locale locale) {
        return new StatusResponse(
                "UP",
                messageSource.getMessage("status.running", null, locale),
                locale.getLanguage(),
                messageSource.getMessage("language.name", null, locale),
                supportedLanguages,
                Instant.now());
    }
}
