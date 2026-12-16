package com.mita.schedule.ui.daily;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mita.schedule.domain.model.DailyEvent;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure formatting/counting helpers for the Daily header subtitle.
 *
 * <p>The date is rendered as {@code EEEE, MMM d} (for example
 * {@code Wednesday, Dec 16}) in {@link Locale#ENGLISH} by default, matching
 * the header specification and keeping unit tests deterministic. The
 * active-task plural text itself is a string resource resolved by the
 * Fragment; this class only supplies the formatted date and the count of
 * enabled events.</p>
 */
public final class DailyHeaderFormatter {

    private static final String DATE_PATTERN = "EEEE, MMM d";
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.ENGLISH);

    private DailyHeaderFormatter() {
    }

    @NonNull
    public static String formatDate(@NonNull LocalDate date) {
        return formatDate(date, Locale.ENGLISH);
    }

    @NonNull
    public static String formatDate(@NonNull LocalDate date, @NonNull Locale locale) {
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(locale, "locale must not be null");
        if (Locale.ENGLISH.equals(locale)) {
            return DATE_FORMATTER.format(date);
        }
        return DateTimeFormatter.ofPattern(DATE_PATTERN, locale).format(date);
    }

    public static int countActiveTasks(@Nullable List<DailyEvent> events) {
        if (events == null) {
            return 0;
        }
        int count = 0;
        for (DailyEvent event : events) {
            if (event != null && event.isEnabled()) {
                count++;
            }
        }
        return count;
    }
}
