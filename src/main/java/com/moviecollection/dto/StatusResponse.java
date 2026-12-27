package com.moviecollection.dto;

import java.time.Instant;
import java.util.List;

// Service status with a localized message, e.g. { "status": "UP", "message": "... სერვისი მუშაობს", "language": "ka", ... }
public record StatusResponse(
        String status,
        String message,
        String language,
        String languageName,
        List<String> supportedLanguages,
        Instant timestamp
) {
}
