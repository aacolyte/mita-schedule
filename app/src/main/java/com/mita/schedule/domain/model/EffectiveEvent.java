package com.mita.schedule.domain.model;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.TitleRules;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.Objects;

public final class EffectiveEvent {

    public static final Comparator<EffectiveEvent> ORDER = new Comparator<EffectiveEvent>() {
        @Override
        public int compare(EffectiveEvent first, EffectiveEvent second) {
            int result = first.startTime.compareTo(second.startTime);
            if (result != 0) {
                return result;
            }
            result = first.endTime.compareTo(second.endTime);
            if (result != 0) {
                return result;
            }
            result = Integer.compare(sourceRank(first.source), sourceRank(second.source));
            if (result != 0) {
                return result;
            }
            result = first.title.compareTo(second.title);
            if (result != 0) {
                return result;
            }
            return Long.compare(first.sourceId, second.sourceId);
        }
    };

    private final LocalDate date;
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final EffectiveSource source;
    private final long sourceId;

    public EffectiveEvent(@NonNull LocalDate date, @NonNull String title,
                          @NonNull LocalTime startTime, @NonNull LocalTime endTime,
                          @NonNull EffectiveSource source, long sourceId) {
        this.date = Objects.requireNonNull(date, "date must not be null");
        this.title = TitleRules.normalize(title);
        this.startTime = Objects.requireNonNull(startTime, "startTime must not be null");
        this.endTime = Objects.requireNonNull(endTime, "endTime must not be null");
        this.source = Objects.requireNonNull(source, "source must not be null");
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
        if (sourceId < 0) {
            throw new IllegalArgumentException("sourceId must not be negative");
        }
        this.sourceId = sourceId;
    }

    private static int sourceRank(EffectiveSource source) {
        switch (source) {
            case OVERRIDE:
                return 0;
            case DAILY:
                return 1;
            default:
                throw new IllegalArgumentException("Unsupported source: " + source);
        }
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

    @NonNull
    public EffectiveSource getSource() {
        return source;
    }

    public long getSourceId() {
        return sourceId;
    }

    @NonNull
    public LocalDateTime startDateTime() {
        return LocalDateTime.of(date, startTime);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EffectiveEvent)) {
            return false;
        }
        EffectiveEvent that = (EffectiveEvent) o;
        return sourceId == that.sourceId
                && date.equals(that.date)
                && title.equals(that.title)
                && startTime.equals(that.startTime)
                && endTime.equals(that.endTime)
                && source == that.source;
    }

    @Override
    public int hashCode() {
        return Objects.hash(date, title, startTime, endTime, source, sourceId);
    }

    @Override
    public String toString() {
        return "EffectiveEvent{"
                + "date=" + date
                + ", title='" + title + '\''
                + ", startTime=" + startTime
                + ", endTime=" + endTime
                + ", source=" + source
                + ", sourceId=" + sourceId
                + '}';
    }
}
