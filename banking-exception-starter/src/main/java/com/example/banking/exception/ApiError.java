package com.example.banking.exception;

import java.time.Instant;
import java.util.List;

public record ApiError(
        Instant timestamp,
        int status,
        String errorCode,
        String message,
        String path,
        List<FieldErrorDetail> details
) {
    public ApiError {
        details = details == null ? List.of() : List.copyOf(details);
    }
}
