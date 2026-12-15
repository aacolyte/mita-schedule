package com.mita.schedule.domain.model;

import androidx.annotation.NonNull;

import java.time.LocalTime;
import java.util.Objects;

public final class TimeRange {

    private final LocalTime start;
    private final LocalTime end;

    public TimeRange(@NonNull LocalTime start, @NonNull LocalTime end) {
        this.start = Objects.requireNonNull(start, "start must not be null");
        this.end = Objects.requireNonNull(end, "end must not be null");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("end must be after start");
        }
    }

    @NonNull
    public LocalTime getStart() {
        return start;
    }

    @NonNull
    public LocalTime getEnd() {
        return end;
    }

    public boolean overlaps(@NonNull TimeRange other) {
        Objects.requireNonNull(other, "other must not be null");
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof TimeRange)) {
            return false;
        }
        TimeRange timeRange = (TimeRange) o;
        return start.equals(timeRange.start) && end.equals(timeRange.end);
    }

    @Override
    public int hashCode() {
        return Objects.hash(start, end);
    }

    @Override
    public String toString() {
        return "TimeRange{" + start + " - " + end + "}";
    }
}
