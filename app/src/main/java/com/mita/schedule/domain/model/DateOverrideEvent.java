package com.mita.schedule.domain.model;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.TitleRules;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

public final class DateOverrideEvent {

    private static final long UNSAVED_ID = 0L;

    private final long id;
    private final LocalDate date;
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;

    private DateOverrideEvent(long id, @NonNull LocalDate date, @NonNull String title,
                              @NonNull LocalTime startTime, @NonNull LocalTime endTime) {
        this.id = id;
        this.date = Objects.requireNonNull(date, "date must not be null");
        this.title = TitleRules.normalize(title);
        this.startTime = Objects.requireNonNull(startTime, "startTime must not be null");
        this.endTime = Objects.requireNonNull(endTime, "endTime must not be null");
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
    }

    @NonNull
    public static DateOverrideEvent draft(@NonNull LocalDate date, @NonNull String title,
                                          @NonNull LocalTime startTime, @NonNull LocalTime endTime) {
        return new DateOverrideEvent(UNSAVED_ID, date, title, startTime, endTime);
    }

    @NonNull
    public DateOverrideEvent withId(long id) {
        if (id < 0) {
            throw new IllegalArgumentException("id must not be negative");
        }
        return new DateOverrideEvent(id, date, title, startTime, endTime);
    }

    public long getId() {
        return id;
    }

    @NonNull
    public LocalDate getDate() {
        return date;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @NonNull
    public LocalTime getStartTime() {
        return startTime;
    }

    @NonNull
    public LocalTime getEndTime() {
        return endTime;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DateOverrideEvent)) {
            return false;
        }
        DateOverrideEvent that = (DateOverrideEvent) o;
        return id == that.id
                && date.equals(that.date)
                && title.equals(that.title)
                && startTime.equals(that.startTime)
                && endTime.equals(that.endTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, date, title, startTime, endTime);
    }

    @Override
    public String toString() {
        return "DateOverrideEvent{"
                + "id=" + id
                + ", date=" + date
                + ", title='" + title + '\''
                + ", startTime=" + startTime
                + ", endTime=" + endTime
                + '}';
    }
}
