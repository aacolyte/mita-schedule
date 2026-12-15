package com.mita.schedule.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class DomainModelsTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);

    @Test
    public void timeRangeRejectsEqualStartAndEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> new TimeRange(time(9, 0), time(9, 0)));
    }

    @Test
    public void timeRangeRejectsReversedRange() {
        assertThrows(IllegalArgumentException.class,
                () -> new TimeRange(time(10, 0), time(9, 0)));
    }

    @Test
    public void timeRangeRejectsNulls() {
        assertThrows(NullPointerException.class, () -> new TimeRange(null, time(9, 0)));
        assertThrows(NullPointerException.class, () -> new TimeRange(time(9, 0), null));
    }

    @Test
    public void timeRangeOverlapsIsStrictAtBoundaries() {
        TimeRange range = new TimeRange(time(9, 0), time(10, 0));

        assertTrue(range.overlaps(new TimeRange(time(9, 30), time(10, 30))));
        assertFalse(range.overlaps(new TimeRange(time(8, 0), time(9, 0))));
        assertFalse(range.overlaps(new TimeRange(time(10, 0), time(11, 0))));
    }

    @Test
    public void dailyEventDraftTrimsTitleAndStartsUnsaved() {
        DailyEvent event = DailyEvent.draft("  Work  ", time(9, 0), time(10, 0), true);

        assertEquals(0L, event.getId());
        assertEquals("Work", event.getTitle());
        assertEquals(time(9, 0), event.getStartTime());
        assertEquals(time(10, 0), event.getEndTime());
        assertTrue(event.isEnabled());
    }

    @Test
    public void dailyEventRejectsInvalidTitle() {
        assertThrows(NullPointerException.class,
                () -> DailyEvent.draft(null, time(9, 0), time(10, 0), true));
        assertThrows(IllegalArgumentException.class,
                () -> DailyEvent.draft("   ", time(9, 0), time(10, 0), true));
        assertThrows(IllegalArgumentException.class,
                () -> DailyEvent.draft(repeat('a', 121), time(9, 0), time(10, 0), true));
    }

    @Test
    public void dailyEventRejectsNonPositiveRange() {
        assertThrows(IllegalArgumentException.class,
                () -> DailyEvent.draft("Work", time(10, 0), time(10, 0), true));
        assertThrows(IllegalArgumentException.class,
                () -> DailyEvent.draft("Work", time(10, 0), time(9, 0), true));
    }

    @Test
    public void dailyEventWithIdRejectsNegativeId() {
        DailyEvent draft = DailyEvent.draft("Work", time(9, 0), time(10, 0), true);

        assertThrows(IllegalArgumentException.class, () -> draft.withId(-1));
    }

    @Test
    public void dailyEventWithIdAndEnabledReturnNewInstances() {
        DailyEvent draft = DailyEvent.draft("Work", time(9, 0), time(10, 0), true);
        DailyEvent saved = draft.withId(7);
        DailyEvent disabled = saved.withEnabled(false);

        assertEquals(0L, draft.getId());
        assertEquals(7L, saved.getId());
        assertTrue(saved.isEnabled());
        assertFalse(disabled.isEnabled());
        assertNotSame(saved, disabled);
    }

    @Test
    public void dateOverrideRejectsInvalidIntervalAndTitle() {
        assertThrows(IllegalArgumentException.class,
                () -> DateOverrideEvent.draft(DATE, "Busy", time(10, 0), time(10, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> DateOverrideEvent.draft(DATE, "   ", time(9, 0), time(10, 0)));
        assertThrows(NullPointerException.class,
                () -> DateOverrideEvent.draft(null, "Busy", time(9, 0), time(10, 0)));
    }

    @Test
    public void dateOverrideWithIdRejectsNegativeId() {
        DateOverrideEvent draft = DateOverrideEvent.draft(DATE, "Busy", time(9, 0), time(10, 0));

        assertThrows(IllegalArgumentException.class, () -> draft.withId(-1));
    }

    @Test
    public void effectiveEventRejectsInvalidIntervalAndNegativeSourceId() {
        assertThrows(IllegalArgumentException.class,
                () -> new EffectiveEvent(DATE, "Work", time(10, 0), time(10, 0),
                        EffectiveSource.DAILY, 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new EffectiveEvent(DATE, "Work", time(9, 0), time(10, 0),
                        EffectiveSource.DAILY, -1L));
        assertThrows(NullPointerException.class,
                () -> new EffectiveEvent(DATE, "Work", time(9, 0), time(10, 0), null, 1L));
    }

    @Test
    public void effectiveEventStartDateTimeCombinesDateAndTime() {
        EffectiveEvent event = new EffectiveEvent(DATE, "Work", time(9, 30), time(10, 0),
                EffectiveSource.DAILY, 1L);

        assertEquals(LocalDateTime.of(DATE, time(9, 30)), event.startDateTime());
    }

    @Test
    public void effectiveEventOrderPutsOverrideFirst() {
        EffectiveEvent daily = new EffectiveEvent(DATE, "A", time(9, 0), time(10, 0),
                EffectiveSource.DAILY, 2L);
        EffectiveEvent override = new EffectiveEvent(DATE, "Z", time(9, 0), time(10, 0),
                EffectiveSource.OVERRIDE, 1L);
        List<EffectiveEvent> events = new ArrayList<>(Arrays.asList(daily, override));

        events.sort(EffectiveEvent.ORDER);

        assertEquals(Arrays.asList(override, daily), events);
    }

    @Test
    public void dayScheduleSortsCopiesAndProtectsEvents() {
        EffectiveEvent late = new EffectiveEvent(DATE, "Late", time(11, 0), time(12, 0),
                EffectiveSource.DAILY, 2L);
        EffectiveEvent early = new EffectiveEvent(DATE, "Early", time(9, 0), time(10, 0),
                EffectiveSource.DAILY, 1L);
        List<EffectiveEvent> source = new ArrayList<>(Arrays.asList(late, early));

        DaySchedule schedule = new DaySchedule(DATE, source);

        assertEquals(Arrays.asList(early, late), schedule.getEvents());
        source.clear();
        assertEquals(2, schedule.getEvents().size());
        assertThrows(UnsupportedOperationException.class,
                () -> schedule.getEvents().add(early));
    }

    @Test
    public void dayScheduleRejectsNullEvent() {
        assertThrows(NullPointerException.class,
                () -> new DaySchedule(DATE, Collections.singletonList((EffectiveEvent) null)));
    }

    private static LocalTime time(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    private static String repeat(char character, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(character);
        }
        return builder.toString();
    }
}
