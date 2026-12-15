package com.mita.schedule.data.mapper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.data.db.entity.DailyEventEntity;
import com.mita.schedule.data.db.entity.DateOverrideEntity;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class MappersTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);

    @Test
    public void dailyEntityMapsToDomainWithAllFields() {
        DailyEventEntity entity = dailyEntity(7L, "Work", time(9, 0), time(17, 0), true);

        DailyEvent event = DailyEventMapper.toDomain(entity);

        assertEquals(7L, event.getId());
        assertEquals("Work", event.getTitle());
        assertEquals(time(9, 0), event.getStartTime());
        assertEquals(time(17, 0), event.getEndTime());
        assertTrue(event.isEnabled());
    }

    @Test
    public void dailyDraftMapsToEntityWithIdZero() {
        DailyEvent draft = DailyEvent.draft("Work", time(9, 0), time(10, 0), true);

        DailyEventEntity entity = DailyEventMapper.toEntity(draft);

        assertEquals(0L, entity.id);
        assertEquals("Work", entity.title);
        assertEquals(time(9, 0), entity.startTime);
        assertEquals(time(10, 0), entity.endTime);
        assertTrue(entity.enabled);
    }

    @Test
    public void dailySavedEventPreservesIdAndDisabledFlag() {
        DailyEvent saved = DailyEvent.draft("Work", time(9, 0), time(10, 0), true)
                .withId(42L)
                .withEnabled(false);

        DailyEventEntity entity = DailyEventMapper.toEntity(saved);

        assertEquals(42L, entity.id);
        assertFalse(entity.enabled);
    }

    @Test
    public void dailyRoundTripPreservesFields() {
        DailyEventEntity entity = dailyEntity(3L, "Gym", time(6, 30), time(7, 45), false);

        DailyEventEntity mapped = DailyEventMapper.toEntity(DailyEventMapper.toDomain(entity));

        assertEquals(entity.id, mapped.id);
        assertEquals(entity.title, mapped.title);
        assertEquals(entity.startTime, mapped.startTime);
        assertEquals(entity.endTime, mapped.endTime);
        assertEquals(entity.enabled, mapped.enabled);
    }

    @Test
    public void dateOverrideEntityMapsToDomainWithAllFields() {
        DateOverrideEntity entity = overrideEntity(5L, DATE, "Lunch", time(12, 0), time(13, 0));

        DateOverrideEvent event = DateOverrideMapper.toDomain(entity);

        assertEquals(5L, event.getId());
        assertEquals(DATE, event.getDate());
        assertEquals("Lunch", event.getTitle());
        assertEquals(time(12, 0), event.getStartTime());
        assertEquals(time(13, 0), event.getEndTime());
    }

    @Test
    public void dateOverrideDraftMapsToEntityWithIdZero() {
        DateOverrideEvent draft =
                DateOverrideEvent.draft(DATE, "Lunch", time(12, 0), time(13, 0));

        DateOverrideEntity entity = DateOverrideMapper.toEntity(draft);

        assertEquals(0L, entity.id);
        assertEquals(DATE, entity.date);
        assertEquals("Lunch", entity.title);
        assertEquals(time(12, 0), entity.startTime);
        assertEquals(time(13, 0), entity.endTime);
    }

    @Test
    public void dateOverrideRoundTripPreservesFields() {
        DateOverrideEntity entity = overrideEntity(9L, DATE, "Call", time(10, 0), time(11, 0));

        DateOverrideEntity mapped =
                DateOverrideMapper.toEntity(DateOverrideMapper.toDomain(entity));

        assertEquals(entity.id, mapped.id);
        assertEquals(entity.date, mapped.date);
        assertEquals(entity.title, mapped.title);
        assertEquals(entity.startTime, mapped.startTime);
        assertEquals(entity.endTime, mapped.endTime);
    }

    @Test
    public void dailyListMappingPreservesOrderAndDoesNotMutateSource() {
        DailyEventEntity early = dailyEntity(1L, "Early", time(8, 0), time(9, 0), true);
        DailyEventEntity late = dailyEntity(2L, "Late", time(17, 0), time(18, 0), true);
        List<DailyEventEntity> entities = Arrays.asList(early, late);

        List<DailyEvent> events = DailyEventMapper.toDomainList(entities);

        assertEquals(2, events.size());
        assertEquals(1L, events.get(0).getId());
        assertEquals(2L, events.get(1).getId());
        assertEquals(1L, early.id);
        assertEquals("Early", early.title);
        assertEquals(time(8, 0), early.startTime);
        assertEquals(time(9, 0), early.endTime);
        assertTrue(early.enabled);
        assertEquals(2L, late.id);
        assertEquals("Late", late.title);
        assertEquals(time(17, 0), late.startTime);
        assertEquals(time(18, 0), late.endTime);
        assertTrue(late.enabled);
    }

    @Test
    public void overrideListMappingPreservesOrderAndDoesNotMutateSource() {
        DateOverrideEntity lunch = overrideEntity(1L, DATE, "Lunch", time(12, 0), time(13, 0));
        DateOverrideEntity call =
                overrideEntity(2L, DATE.plusDays(1), "Call", time(10, 0), time(11, 0));
        List<DateOverrideEntity> entities = Arrays.asList(lunch, call);

        List<DateOverrideEvent> events = DateOverrideMapper.toDomainList(entities);

        assertEquals(2, events.size());
        assertEquals(1L, events.get(0).getId());
        assertEquals(2L, events.get(1).getId());
        assertEquals(DATE, lunch.date);
        assertEquals("Lunch", lunch.title);
        assertEquals(time(12, 0), lunch.startTime);
        assertEquals(time(13, 0), lunch.endTime);
        assertEquals(DATE.plusDays(1), call.date);
        assertEquals("Call", call.title);
    }

    @Test
    public void repeatedMappingOfSameEntityProducesEqualDomainValues() {
        DailyEventEntity entity = dailyEntity(4L, "Work", time(9, 0), time(17, 0), true);

        assertEquals(DailyEventMapper.toDomain(entity), DailyEventMapper.toDomain(entity));
    }

    @Test
    public void listMappingOfEmptyInputReturnsEmptyList() {
        assertTrue(DailyEventMapper.toDomainList(Collections.emptyList()).isEmpty());
        assertTrue(DateOverrideMapper.toDomainList(Collections.emptyList()).isEmpty());
    }

    private static DailyEventEntity dailyEntity(long id, String title, LocalTime start,
                                                LocalTime end, boolean enabled) {
        DailyEventEntity entity = new DailyEventEntity();
        entity.id = id;
        entity.title = title;
        entity.startTime = start;
        entity.endTime = end;
        entity.enabled = enabled;
        return entity;
    }

    private static DateOverrideEntity overrideEntity(long id, LocalDate date, String title,
                                                     LocalTime start, LocalTime end) {
        DateOverrideEntity entity = new DateOverrideEntity();
        entity.id = id;
        entity.date = date;
        entity.title = title;
        entity.startTime = start;
        entity.endTime = end;
        return entity;
    }

    private static LocalTime time(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }
}
