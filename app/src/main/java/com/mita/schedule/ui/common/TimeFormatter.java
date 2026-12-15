package com.mita.schedule.ui.common;

import android.content.Context;

import androidx.annotation.NonNull;

import com.mita.schedule.R;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Objects;

public final class TimeFormatter {

    private TimeFormatter() {
    }

    @NonNull
    public static String format(@NonNull LocalTime time) {
        return format(time, Locale.getDefault());
    }

    @NonNull
    public static String format(@NonNull LocalTime time, @NonNull Locale locale) {
        Objects.requireNonNull(time, "time must not be null");
        Objects.requireNonNull(locale, "locale must not be null");
        return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                .withLocale(locale)
                .format(time);
    }

    @NonNull
    public static String formatRange(@NonNull Context context, @NonNull LocalTime start,
                                     @NonNull LocalTime end) {
        Objects.requireNonNull(context, "context must not be null");
        return format(start)
                + " " + context.getString(R.string.time_range_separator) + " "
                + format(end);
    }
}
