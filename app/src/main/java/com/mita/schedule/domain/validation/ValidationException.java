package com.mita.schedule.domain.validation;

import androidx.annotation.NonNull;

import java.util.Objects;

public final class ValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public enum Reason {
        TITLE_REQUIRED,
        INVALID_TIME_RANGE
    }

    private final Reason reason;

    public ValidationException(@NonNull Reason reason) {
        super(Objects.requireNonNull(reason, "reason must not be null").name());
        this.reason = reason;
    }

    @NonNull
    public Reason getReason() {
        return reason;
    }
}
