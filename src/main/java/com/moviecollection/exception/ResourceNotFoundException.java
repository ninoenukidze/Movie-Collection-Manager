package com.moviecollection.exception;

import java.util.Locale;

// Thrown when a requested director, movie, genre or user does not exist (mapped to HTTP 404)
public class ResourceNotFoundException extends LocalizedException {

    // E.g. ("Movie", 99) -> key "error.notFound.movie", English text "Movie not found with id 99"
    public ResourceNotFoundException(String resourceName, Long id) {
        super("error.notFound." + resourceName.toLowerCase(Locale.ROOT),
                resourceName + " not found with id " + id,
                // Passed as text so that 1000 is not formatted as "1,000"
                String.valueOf(id));
    }

    public ResourceNotFoundException(String messageKey, String defaultMessage, Object... messageArgs) {
        super(messageKey, defaultMessage, messageArgs);
    }
}
