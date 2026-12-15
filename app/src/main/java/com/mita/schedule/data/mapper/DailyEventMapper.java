package com.mita.schedule.data.mapper;

import androidx.annotation.NonNull;

import com.mita.schedule.data.db.entity.DailyEventEntity;
import com.mita.schedule.domain.model.DailyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class DailyEventMapper {

    private DailyEventMapper() {
    }

    @NonNull
    public static DailyEvent toDomain(@NonNull DailyEventEntity entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        return DailyEvent.draft(entity.title, entity.startTime, entity.endTime, entity.enabled)
                .withId(entity.id);
    }

    @NonNull
    public static DailyEventEntity toEntity(@NonNull DailyEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        DailyEventEntity entity = new DailyEventEntity();
        entity.id = event.getId();
        entity.title = event.getTitle();
        entity.startTime = event.getStartTime();
        entity.endTime = event.getEndTime();
        entity.enabled = event.isEnabled();
        return entity;
    }

    @NonNull
    public static List<DailyEvent> toDomainList(@NonNull List<DailyEventEntity> entities) {
        Objects.requireNonNull(entities, "entities must not be null");
        List<DailyEvent> events = new ArrayList<>(entities.size());
        for (DailyEventEntity entity : entities) {
            events.add(toDomain(entity));
        }
        return events;
    }
}
