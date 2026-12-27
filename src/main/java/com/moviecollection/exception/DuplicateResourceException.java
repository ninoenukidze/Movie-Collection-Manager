package com.moviecollection.exception;

// Thrown when something that must be unique already exists, e.g. a taken username (mapped to HTTP 409)
public class DuplicateResourceException extends LocalizedException {

    public DuplicateResourceException(String messageKey, String defaultMessage, Object... messageArgs) {
        super(messageKey, defaultMessage, messageArgs);
    }
}
