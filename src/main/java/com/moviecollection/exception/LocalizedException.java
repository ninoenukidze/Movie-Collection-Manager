package com.moviecollection.exception;

/**
 * Base class for the application's own exceptions.
 * <p>
 * Each exception carries a message <b>key</b> plus arguments, which GlobalExceptionHandler translates into
 * the client's language using messages*.properties. {@link #getMessage()} stays a plain English text: that
 * is what goes into the log files, and what is shown if a key is missing from every messages file.
 */
public abstract class LocalizedException extends RuntimeException {

    private final String messageKey;
    private final Object[] messageArgs;

    protected LocalizedException(String messageKey, String defaultMessage, Object... messageArgs) {
        super(defaultMessage);
        this.messageKey = messageKey;
        this.messageArgs = messageArgs;
    }

    // Key in messages*.properties, e.g. "error.notFound.movie"
    public String getMessageKey() {
        return messageKey;
    }

    // Values for the {0}, {1}, ... placeholders of the message
    public Object[] getMessageArgs() {
        return messageArgs.clone();
    }
}
