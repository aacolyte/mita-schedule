package com.mita.schedule.data.db.converter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.Test;

public class TimeConvertersTest {

    @Test
    public void localTimeRoundTripsThroughSecondOfDay() {
        LocalTime time = LocalTime.of(9, 30, 15);

        Integer seconds = TimeConverters.fromLocalTime(time);

        assertEquals(Integer.valueOf(34215), seconds);
        assertEquals(time, TimeConverters.toLocalTime(seconds));
    }

    @Test
    public void localTimeRoundTripsAtDayBoundaries() {
        LocalTime midnight = LocalTime.MIDNIGHT;
        LocalTime lastSecond = LocalTime.of(23, 59, 59);

        assertEquals(midnight, TimeConverters.toLocalTime(TimeConverters.fromLocalTime(midnight)));
        assertEquals(lastSecond,
                TimeConverters.toLocalTime(TimeConverters.fromLocalTime(lastSecond)));
    }

    @Test
    public void localTimeConverterHandlesNulls() {
        assertNull(TimeConverters.fromLocalTime(null));
        assertNull(TimeConverters.toLocalTime(null));
    }

    @Test
    public void localDateRoundTripsThroughIsoString() {
        LocalDate date = LocalDate.of(2026, 12, 15);

        String iso = TimeConverters.fromLocalDate(date);

        assertEquals("2026-12-15", iso);
        assertEquals(date, TimeConverters.toLocalDate(iso));
    }

    @Test
    public void isoDateStringsSortLexicographicallyInChronologicalOrder() {
        String earlier = TimeConverters.fromLocalDate(LocalDate.of(2026, 1, 9));
        String later = TimeConverters.fromLocalDate(LocalDate.of(2026, 10, 1));

        assertTrue(earlier.compareTo(later) < 0);
    }

    @Test
    public void localDateConverterHandlesNulls() {
        assertNull(TimeConverters.fromLocalDate(null));
        assertNull(TimeConverters.toLocalDate(null));
    }
}
