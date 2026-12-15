package com.mita.schedule.domain.model;

import androidx.annotation.NonNull;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;

public final class Reminder {

    private final String reminderId;
    private final LocalDateTime triggerAt;
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;

    private Reminder(@NonNull String reminderId, @NonNull LocalDateTime triggerAt,
                     @NonNull String title, @NonNull LocalTime startTime,
                     @NonNull LocalTime endTime) {
        this.reminderId = Objects.requireNonNull(reminderId, "reminderId must not be null");
        this.triggerAt = Objects.requireNonNull(triggerAt, "triggerAt must not be null");
        this.title = Objects.requireNonNull(title, "title must not be null");
        this.startTime = Objects.requireNonNull(startTime, "startTime must not be null");
        this.endTime = Objects.requireNonNull(endTime, "endTime must not be null");
    }

    @NonNull
    public static Reminder from(@NonNull EffectiveEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        String prefix = event.getSource() == EffectiveSource.DAILY ? "daily" : "override";
        String reminderId = prefix + ":" + event.getSourceId() + ":" + event.getDate();
        return new Reminder(reminderId, event.startDateTime(), event.getTitle(),
                event.getStartTime(), event.getEndTime());
    }

    @NonNull
    public String getReminderId() {
        return reminderId;
    }

    @NonNull
    public LocalDateTime getTriggerAt() {
        return triggerAt;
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
        if (!(o instanceof Reminder)) {
            return false;
        }
        Reminder that = (Reminder) o;
        return reminderId.equals(that.reminderId)
                && triggerAt.equals(that.triggerAt)
                && title.equals(that.title)
                && startTime.equals(that.startTime)
                && endTime.equals(that.endTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reminderId, triggerAt, title, startTime, endTime);
    }

    @Override
    public String toString() {
        return "Reminder{"
                + "reminderId='" + reminderId + '\''
                + ", triggerAt=" + triggerAt
                + ", title='" + title + '\''
                + ", startTime=" + startTime
                + ", endTime=" + endTime
                + '}';
    }
}
