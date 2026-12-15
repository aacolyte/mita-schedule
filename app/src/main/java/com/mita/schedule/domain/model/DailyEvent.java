package com.mita.schedule.domain.model;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.TitleRules;

import java.time.LocalTime;
import java.util.Objects;

public final class DailyEvent {

    private static final long UNSAVED_ID = 0L;

    private final long id;
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final boolean enabled;

    private DailyEvent(long id, @NonNull String title, @NonNull LocalTime startTime,
                       @NonNull LocalTime endTime, boolean enabled) {
        this.id = id;
        this.title = TitleRules.normalize(title);
        this.startTime = Objects.requireNonNull(startTime, "startTime must not be null");
        this.endTime = Objects.requireNonNull(endTime, "endTime must not be null");
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
        this.enabled = enabled;
    }

    @NonNull
    public static DailyEvent draft(@NonNull String title, @NonNull LocalTime startTime,
                                   @NonNull LocalTime endTime, boolean enabled) {
        return new DailyEvent(UNSAVED_ID, title, startTime, endTime, enabled);
    }

    @NonNull
    public DailyEvent withId(long id) {
        if (id < 0) {
            throw new IllegalArgumentException("id must not be negative");
        }
        return new DailyEvent(id, title, startTime, endTime, enabled);
    }

    @NonNull
    public DailyEvent withEnabled(boolean enabled) {
        return new DailyEvent(id, title, startTime, endTime, enabled);
    }

    public long getId() {
        return id;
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

    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DailyEvent)) {
            return false;
        }
        DailyEvent dailyEvent = (DailyEvent) o;
        return id == dailyEvent.id
                && enabled == dailyEvent.enabled
                && title.equals(dailyEvent.title)
                && startTime.equals(dailyEvent.startTime)
                && endTime.equals(dailyEvent.endTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, startTime, endTime, enabled);
    }

    @Override
    public String toString() {
        return "DailyEvent{"
                + "id=" + id
                + ", title='" + title + '\''
                + ", startTime=" + startTime
                + ", endTime=" + endTime
                + ", enabled=" + enabled
                + '}';
    }
}
