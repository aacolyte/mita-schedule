package com.mita.schedule.domain.validation;

import androidx.annotation.Nullable;

import com.mita.schedule.domain.common.TitleRules;

import java.time.LocalTime;

public final class EventValidator {

    private EventValidator() {
    }

    public static void requireValidTitle(@Nullable String title) {
        if (title == null) {
            throw new ValidationException(ValidationException.Reason.TITLE_REQUIRED);
        }
        String trimmed = title.trim();
        if (trimmed.isEmpty() || trimmed.length() > TitleRules.MAX_TITLE_LENGTH) {
            throw new ValidationException(ValidationException.Reason.TITLE_REQUIRED);
        }
    }

    public static void requireValidTimeRange(@Nullable LocalTime start, @Nullable LocalTime end) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new ValidationException(ValidationException.Reason.INVALID_TIME_RANGE);
        }
    }
}
