package com.mita.schedule.domain.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.Test;

public class ReminderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);

    @Test
    public void fromBuildsDailyReminderWithStableId() {
        EffectiveEvent event = new EffectiveEvent(DATE, "Work", time(9, 0), time(10, 0),
                EffectiveSource.DAILY, 7L);

        Reminder reminder = Reminder.from(event);

        assertEquals("daily:7:2026-12-15", reminder.getReminderId());
        assertEquals(LocalDateTime.of(DATE, time(9, 0)), reminder.getTriggerAt());
        assertEquals("Work", reminder.getTitle());
        assertEquals(time(9, 0), reminder.getStartTime());
        assertEquals(time(10, 0), reminder.getEndTime());
    }

    @Test
    public void fromBuildsOverrideReminderWithStableId() {
        EffectiveEvent event = new EffectiveEvent(DATE, "Call", time(10, 0), time(11, 0),
                EffectiveSource.OVERRIDE, 3L);

        Reminder reminder = Reminder.from(event);

        assertEquals("override:3:2026-12-15", reminder.getReminderId());
    }

    @Test
    public void invalidReminderIdsAreRejected() throws Exception {
        Constructor<Reminder> constructor = Reminder.class.getDeclaredConstructor(
                String.class, LocalDateTime.class, String.class, LocalTime.class, LocalTime.class);
        constructor.setAccessible(true);

        assertRejected(constructor, "work:1:2026-12-15");
        assertRejected(constructor, "daily:abc:2026-12-15");
        assertRejected(constructor, "daily:1:");
        assertRejected(constructor, "daily:1:2026-13-40");
        assertRejected(constructor, "daily:1");
    }

    private static void assertRejected(Constructor<Reminder> constructor, String reminderId) {
        InvocationTargetException thrown = assertThrows(InvocationTargetException.class,
                () -> constructor.newInstance(reminderId, LocalDateTime.of(DATE, time(9, 0)),
                        "Work", time(9, 0), time(10, 0)));

        assertTrue(thrown.getCause() instanceof IllegalArgumentException);
    }

    private static LocalTime time(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }
}
