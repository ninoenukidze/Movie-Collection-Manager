package com.moviecollection.exception;

// Thrown when an uploaded file cannot be accepted, e.g. it is empty or not an image (mapped to HTTP 400)
public class InvalidFileException extends LocalizedException {

    public InvalidFileException(String messageKey, String defaultMessage) {
        super(messageKey, defaultMessage);
    }
}
