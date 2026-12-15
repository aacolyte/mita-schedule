package com.mita.schedule.data.mapper;

import androidx.annotation.NonNull;

import com.mita.schedule.data.db.entity.DateOverrideEntity;
import com.mita.schedule.domain.model.DateOverrideEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class DateOverrideMapper {

    private DateOverrideMapper() {
    }

    @NonNull
    public static DateOverrideEvent toDomain(@NonNull DateOverrideEntity entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        return DateOverrideEvent.draft(
                        entity.date, entity.title, entity.startTime, entity.endTime)
                .withId(entity.id);
    }

    @NonNull
    public static DateOverrideEntity toEntity(@NonNull DateOverrideEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        DateOverrideEntity entity = new DateOverrideEntity();
        entity.id = event.getId();
        entity.date = event.getDate();
        entity.title = event.getTitle();
        entity.startTime = event.getStartTime();
        entity.endTime = event.getEndTime();
        return entity;
    }

    @NonNull
    public static List<DateOverrideEvent> toDomainList(
            @NonNull List<DateOverrideEntity> entities) {
        Objects.requireNonNull(entities, "entities must not be null");
        List<DateOverrideEvent> events = new ArrayList<>(entities.size());
        for (DateOverrideEntity entity : entities) {
            events.add(toDomain(entity));
        }
        return events;
    }
}
