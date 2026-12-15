package com.mita.schedule.domain.model;

import androidx.annotation.NonNull;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class DaySchedule {

    private final LocalDate date;
    private final List<EffectiveEvent> events;

    public DaySchedule(@NonNull LocalDate date, @NonNull List<EffectiveEvent> events) {
        this.date = Objects.requireNonNull(date, "date must not be null");
        List<EffectiveEvent> source = Objects.requireNonNull(events, "events must not be null");
        List<EffectiveEvent> sorted = new ArrayList<>(source.size());
        for (EffectiveEvent event : source) {
            sorted.add(Objects.requireNonNull(event, "event must not be null"));
        }
        sorted.sort(EffectiveEvent.ORDER);
        this.events = Collections.unmodifiableList(sorted);
    }

    @NonNull
    public LocalDate getDate() {
        return date;
    }

    @NonNull
    public List<EffectiveEvent> getEvents() {
        return events;
    }

    public boolean isEmpty() {
        return events.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DaySchedule)) {
            return false;
        }
        DaySchedule that = (DaySchedule) o;
        return date.equals(that.date) && events.equals(that.events);
    }

    @Override
    public int hashCode() {
        return Objects.hash(date, events);
    }

    @Override
    public String toString() {
        return "DaySchedule{date=" + date + ", events=" + events + '}';
    }
}
