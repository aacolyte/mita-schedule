package com.mita.schedule.domain.resolver;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.model.EffectiveEvent;
import com.mita.schedule.domain.model.EffectiveSource;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

public class EffectiveScheduleResolverTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);

    private EffectiveScheduleResolver resolver;

    @Before
    public void setUp() {
        resolver = new EffectiveScheduleResolver(new UnionSubtractPolicy());
    }

    @Test
    public void case01_overrideSplitsDailyEvent() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, true)),
                Collections.singletonList(override(2L, "Lunch", 10, 0, 11, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(3, events.size());
        assertEvent(events.get(0), "Work", 9, 0, 10, 0, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(1), "Lunch", 10, 0, 11, 0, EffectiveSource.OVERRIDE, 2L);
        assertEvent(events.get(2), "Work", 11, 0, 12, 0, EffectiveSource.DAILY, 1L);
    }

    @Test
    public void case02_overrideFullyCoversDailyEvent() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 10, 0, true)),
                Collections.singletonList(override(2L, "Busy", 8, 0, 11, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(1, events.size());
        assertEvent(events.get(0), "Busy", 8, 0, 11, 0, EffectiveSource.OVERRIDE, 2L);
    }

    @Test
    public void case03_overrideTrimsLeftEdge() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, true)),
                Collections.singletonList(override(2L, "Busy", 8, 0, 10, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(2, events.size());
        assertEvent(events.get(0), "Busy", 8, 0, 10, 0, EffectiveSource.OVERRIDE, 2L);
        assertEvent(events.get(1), "Work", 10, 0, 12, 0, EffectiveSource.DAILY, 1L);
    }

    @Test
    public void case04_overrideTrimsRightEdge() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, true)),
                Collections.singletonList(override(2L, "Busy", 11, 0, 13, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(2, events.size());
        assertEvent(events.get(0), "Work", 9, 0, 11, 0, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(1), "Busy", 11, 0, 13, 0, EffectiveSource.OVERRIDE, 2L);
    }

    @Test
    public void case05_multipleOverridesSplitDailyEvent() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 17, 0, true)),
                Arrays.asList(
                        override(2L, "Lunch", 12, 0, 13, 0),
                        override(3L, "Call", 10, 0, 11, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(5, events.size());
        assertEvent(events.get(0), "Work", 9, 0, 10, 0, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(1), "Call", 10, 0, 11, 0, EffectiveSource.OVERRIDE, 3L);
        assertEvent(events.get(2), "Work", 11, 0, 12, 0, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(3), "Lunch", 12, 0, 13, 0, EffectiveSource.OVERRIDE, 2L);
        assertEvent(events.get(4), "Work", 13, 0, 17, 0, EffectiveSource.DAILY, 1L);
    }

    @Test
    public void case06_overlappingOverridesUseUnionForTrimming() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 14, 0, true)),
                Arrays.asList(
                        override(2L, "A", 10, 0, 12, 0),
                        override(3L, "B", 11, 0, 13, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(4, events.size());
        assertEvent(events.get(0), "Work", 9, 0, 10, 0, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(1), "A", 10, 0, 12, 0, EffectiveSource.OVERRIDE, 2L);
        assertEvent(events.get(2), "B", 11, 0, 13, 0, EffectiveSource.OVERRIDE, 3L);
        assertEvent(events.get(3), "Work", 13, 0, 14, 0, EffectiveSource.DAILY, 1L);
    }

    @Test
    public void case07_adjacentRecurringEventsStaySeparate() {
        DaySchedule schedule = resolver.resolve(DATE,
                Arrays.asList(
                        daily(1L, "First", 10, 0, 11, 0, true),
                        daily(2L, "Second", 11, 0, 12, 0, true)),
                Collections.emptyList());

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(2, events.size());
        assertEvent(events.get(0), "First", 10, 0, 11, 0, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(1), "Second", 11, 0, 12, 0, EffectiveSource.DAILY, 2L);
    }

    @Test
    public void case08_overrideEqualToDailyReplacesIt() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 10, 0, 11, 0, true)),
                Collections.singletonList(override(2L, "Busy", 10, 0, 11, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(1, events.size());
        assertEvent(events.get(0), "Busy", 10, 0, 11, 0, EffectiveSource.OVERRIDE, 2L);
    }

    @Test
    public void case09_overrideTouchingBoundaryCreatesNoEmptySlice() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 10, 0, 11, 0, true)),
                Collections.singletonList(override(2L, "Busy", 11, 0, 12, 0)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(2, events.size());
        assertEvent(events.get(0), "Work", 10, 0, 11, 0, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(1), "Busy", 11, 0, 12, 0, EffectiveSource.OVERRIDE, 2L);
    }

    @Test
    public void case11_emptyDayProducesEmptySchedule() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.emptyList(),
                Collections.emptyList());

        assertTrue(schedule.isEmpty());
        assertEquals(DATE, schedule.getDate());
    }

    @Test
    public void case12_disabledDailyEventIsExcluded() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, false)),
                Collections.emptyList());

        assertTrue(schedule.isEmpty());
    }

    @Test
    public void case13_allDayOverrideCoversDailyEvent() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, true)),
                Collections.singletonList(override(2L, "Busy", 0, 0, 23, 59)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(1, events.size());
        assertEvent(events.get(0), "Busy", 0, 0, 23, 59, EffectiveSource.OVERRIDE, 2L);
    }

    @Test
    public void case25_overlappingRecurringEventsAreTrimmedIndependently() {
        DaySchedule schedule = resolver.resolve(DATE,
                Arrays.asList(
                        daily(1L, "Work", 9, 0, 12, 0, true),
                        daily(2L, "Standup", 10, 0, 11, 0, true)),
                Collections.singletonList(override(3L, "Call", 10, 30, 10, 45)));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(5, events.size());
        assertEvent(events.get(0), "Work", 9, 0, 10, 30, EffectiveSource.DAILY, 1L);
        assertEvent(events.get(1), "Standup", 10, 0, 10, 30, EffectiveSource.DAILY, 2L);
        assertEvent(events.get(2), "Call", 10, 30, 10, 45, EffectiveSource.OVERRIDE, 3L);
        assertEvent(events.get(3), "Standup", 10, 45, 11, 0, EffectiveSource.DAILY, 2L);
        assertEvent(events.get(4), "Work", 10, 45, 12, 0, EffectiveSource.DAILY, 1L);
    }

    @Test
    public void overridesOnAnotherDateAreIgnored() {
        DateOverrideEvent otherDay = DateOverrideEvent.draft(
                DATE.plusDays(1), "Later", time(10, 0), time(11, 0)).withId(2L);

        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, true)),
                Collections.singletonList(otherDay));

        List<EffectiveEvent> events = schedule.getEvents();
        assertEquals(1, events.size());
        assertEvent(events.get(0), "Work", 9, 0, 12, 0, EffectiveSource.DAILY, 1L);
    }

    @Test
    public void eventsAreDefensivelyCopiedAndUnmodifiable() {
        DaySchedule schedule = resolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, true)),
                Collections.emptyList());

        assertThrows(UnsupportedOperationException.class,
                () -> schedule.getEvents().add(schedule.getEvents().get(0)));
    }

    @Test
    public void overlapPolicyReceivesUnmodifiableBlockers() {
        OverlapPolicy mutatingPolicy = (base, blockers) -> {
            blockers.clear();
            return Collections.singletonList(base);
        };
        EffectiveScheduleResolver mutatingResolver = new EffectiveScheduleResolver(mutatingPolicy);

        assertThrows(UnsupportedOperationException.class, () -> mutatingResolver.resolve(DATE,
                Collections.singletonList(daily(1L, "Work", 9, 0, 12, 0, true)),
                Collections.singletonList(override(2L, "Busy", 10, 0, 11, 0))));
    }

    private static LocalTime time(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    private static DailyEvent daily(long id, String title, int startHour, int startMinute,
                                    int endHour, int endMinute, boolean enabled) {
        return DailyEvent.draft(title, time(startHour, startMinute), time(endHour, endMinute), enabled)
                .withId(id);
    }

    private static DateOverrideEvent override(long id, String title, int startHour, int startMinute,
                                              int endHour, int endMinute) {
        return DateOverrideEvent.draft(DATE, title, time(startHour, startMinute), time(endHour, endMinute))
                .withId(id);
    }

    private static void assertEvent(EffectiveEvent event, String title, int startHour, int startMinute,
                                    int endHour, int endMinute, EffectiveSource source, long sourceId) {
        assertEquals(DATE, event.getDate());
        assertEquals(title, event.getTitle());
        assertEquals(time(startHour, startMinute), event.getStartTime());
        assertEquals(time(endHour, endMinute), event.getEndTime());
        assertEquals(source, event.getSource());
        assertEquals(sourceId, event.getSourceId());
    }
}
