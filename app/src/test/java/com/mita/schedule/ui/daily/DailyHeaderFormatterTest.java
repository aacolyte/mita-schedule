package com.mita.schedule.ui.daily;

import static org.junit.Assert.assertEquals;

import com.mita.schedule.domain.model.DailyEvent;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class DailyHeaderFormatterTest {

    @Test
    public void formatDateUsesFullWeekdayAndShortMonthDay() {
        assertEquals("Wednesday, Dec 16",
                DailyHeaderFormatter.formatDate(LocalDate.of(2026, 12, 16)));
        assertEquals("Monday, Jan 5",
                DailyHeaderFormatter.formatDate(LocalDate.of(2026, 1, 5)));
    }

    @Test
    public void countActiveTasksReturnsZeroForNullAndEmptyLists() {
        assertEquals(0, DailyHeaderFormatter.countActiveTasks(null));
        assertEquals(0, DailyHeaderFormatter.countActiveTasks(Collections.emptyList()));
    }

    @Test
    public void countActiveTasksCountsOnlyEnabledEvents() {
        DailyEvent enabled1 = event(1L, true);
        DailyEvent enabled2 = event(2L, true);
        DailyEvent disabled = event(3L, false);

        assertEquals(2, DailyHeaderFormatter.countActiveTasks(
                List.of(enabled1, disabled, enabled2)));
        assertEquals(1, DailyHeaderFormatter.countActiveTasks(List.of(enabled1)));
        assertEquals(0, DailyHeaderFormatter.countActiveTasks(List.of(disabled)));
    }

    private static DailyEvent event(long id, boolean enabled) {
        return DailyEvent.draft("Event " + id,
                LocalTime.of(9, 0), LocalTime.of(10, 0), enabled).withId(id);
    }
}
