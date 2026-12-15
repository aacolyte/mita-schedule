package com.mita.schedule.domain.common;

import androidx.annotation.NonNull;

import java.util.Objects;

public final class TitleRules {

    public static final int MAX_TITLE_LENGTH = 120;

    private TitleRules() {
    }

    @NonNull
    public static String normalize(@NonNull String title) {
        String normalized = Objects.requireNonNull(title, "title must not be null").trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        if (normalized.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException(
                    "title must not exceed " + MAX_TITLE_LENGTH + " characters");
        }
        return normalized;
    }
}
