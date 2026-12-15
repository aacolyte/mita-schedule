package com.mita.schedule.domain.model;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.TitleRules;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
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
        this.reminderId = requireValidReminderId(reminderId);
        this.triggerAt = Objects.requireNonNull(triggerAt, "triggerAt must not be null");
        this.title = TitleRules.normalize(title);
        this.startTime = Objects.requireNonNull(startTime, "startTime must not be null");
        this.endTime = Objects.requireNonNull(endTime, "endTime must not be null");
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("endTime must be after startTime");
        }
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
    private static String requireValidReminderId(@NonNull String reminderId) {
        String value = Objects.requireNonNull(reminderId, "reminderId must not be null");
        int firstColon = value.indexOf(':');
        int lastColon = value.lastIndexOf(':');
        if (firstColon <= 0 || firstColon == lastColon) {
            throw new IllegalArgumentException("reminderId must use <source>:<rowId>:<date>");
        }
        String source = value.substring(0, firstColon);
        if (!"daily".equals(source) && !"override".equals(source)) {
            throw new IllegalArgumentException("reminderId source must be daily or override");
        }
        String rowId = value.substring(firstColon + 1, lastColon);
        if (rowId.isEmpty()) {
            throw new IllegalArgumentException("reminderId rowId must not be empty");
        }
        for (int i = 0; i < rowId.length(); i++) {
            if (!Character.isDigit(rowId.charAt(i))) {
                throw new IllegalArgumentException("reminderId rowId must be numeric");
            }
        }
        String date = value.substring(lastColon + 1);
        if (date.isEmpty()) {
            throw new IllegalArgumentException("reminderId date must not be empty");
        }
        try {
            LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("reminderId date must be ISO yyyy-MM-dd", e);
        }
        return value;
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
