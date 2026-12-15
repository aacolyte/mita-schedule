package com.mita.schedule.domain.usecase.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.model.EffectiveSource;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;
import com.mita.schedule.domain.resolver.UnionSubtractPolicy;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.junit.Before;
import org.junit.Test;

public class GetEffectiveScheduleUseCasesTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);

    private FakeDailyEventReader dailyReader;
    private FakeDateOverrideReader overrideReader;
    private EffectiveScheduleResolver resolver;
    private GetEffectiveDayUseCase dayUseCase;
    private GetEffectiveRangeUseCase rangeUseCase;

    @Before
    public void setUp() {
        dailyReader = new FakeDailyEventReader();
        overrideReader = new FakeDateOverrideReader();
        resolver = new EffectiveScheduleResolver(new UnionSubtractPolicy());
        dayUseCase = new GetEffectiveDayUseCase(dailyReader, overrideReader, resolver);
        rangeUseCase = new GetEffectiveRangeUseCase(dailyReader, overrideReader, resolver);
    }

    @Test
    public void getDayResolvesEnabledDailyTrimmedByOverrideAndExcludesDisabled()
            throws Exception {
        dailyReader.enabled = Arrays.asList(
                daily(1L, "Work", 9, 0, 17, 0, true),
                daily(2L, "Gym", 18, 0, 19, 0, false));
        overrideReader.overrides = Collections.singletonList(
                override(5L, DATE, "Lunch", 12, 0, 13, 0));

        DaySchedule schedule = dayUseCase.execute(DATE).get();

        assertEquals(DATE, schedule.getDate());
        assertEquals(3, schedule.getEvents().size());
        // Full expected sequence: 09-12 Work, 12-13 Lunch, 13-17 Work.
        assertEquals("Work", schedule.getEvents().get(0).getTitle());
        assertEquals(EffectiveSource.DAILY, schedule.getEvents().get(0).getSource());
        assertEquals(LocalTime.of(9, 0), schedule.getEvents().get(0).getStartTime());
        assertEquals(LocalTime.of(12, 0), schedule.getEvents().get(0).getEndTime());
        assertEquals("Lunch", schedule.getEvents().get(1).getTitle());
        assertEquals(EffectiveSource.OVERRIDE, schedule.getEvents().get(1).getSource());
        assertEquals(LocalTime.of(13, 0), schedule.getEvents().get(2).getStartTime());
        assertEquals(LocalTime.of(17, 0), schedule.getEvents().get(2).getEndTime());
    }

    @Test
    public void getDayWithNullDateFailsWithoutReading() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> dayUseCase.execute(null).get());

        assertTrue(thrown.getCause() instanceof NullPointerException);
        assertEquals(0, dailyReader.getEnabledCalls);
        assertEquals(0, overrideReader.getForDateCalls);
    }

    @Test
    public void getRangeIncludesBothEndpointsInChronologicalOrder() throws Exception {
        dailyReader.enabled = Collections.singletonList(daily(1L, "Work", 9, 0, 10, 0, true));

        Map<LocalDate, DaySchedule> range = rangeUseCase
                .execute(DATE, DATE.plusDays(2)).get();

        assertEquals(Arrays.asList(DATE, DATE.plusDays(1), DATE.plusDays(2)),
                new ArrayList<>(range.keySet()));
        for (DaySchedule day : range.values()) {
            assertEquals(1, day.getEvents().size());
            assertEquals("Work", day.getEvents().get(0).getTitle());
        }
    }

    @Test
    public void getRangeOverrideAffectsOnlyItsOwnDate() throws Exception {
        dailyReader.enabled = Collections.singletonList(daily(1L, "Work", 9, 0, 17, 0, true));
        overrideReader.overrides = Collections.singletonList(
                override(5L, DATE.plusDays(1), "Lunch", 12, 0, 13, 0));

        Map<LocalDate, DaySchedule> range = rangeUseCase
                .execute(DATE, DATE.plusDays(2)).get();

        assertEquals(1, range.get(DATE).getEvents().size());
        assertEquals(3, range.get(DATE.plusDays(1)).getEvents().size());
        assertEquals(1, range.get(DATE.plusDays(2)).getEvents().size());
    }

    @Test
    public void getRangeWithReversedBoundsIsRejected() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> rangeUseCase.execute(DATE.plusDays(1), DATE).get());

        assertTrue(thrown.getCause() instanceof IllegalArgumentException);
        assertEquals(0, dailyReader.getEnabledCalls);
    }

    @Test
    public void getRangeResultMapIsUnmodifiable() throws Exception {
        Map<LocalDate, DaySchedule> range = rangeUseCase.execute(DATE, DATE).get();

        assertThrows(UnsupportedOperationException.class,
                () -> range.put(DATE.plusDays(1), range.get(DATE)));
    }

    private static DailyEvent daily(long id, String title, int startHour, int startMinute,
                                    int endHour, int endMinute, boolean enabled) {
        return DailyEvent.draft(title, LocalTime.of(startHour, startMinute),
                LocalTime.of(endHour, endMinute), enabled).withId(id);
    }

    private static DateOverrideEvent override(long id, LocalDate date, String title,
                                              int startHour, int startMinute,
                                              int endHour, int endMinute) {
        return DateOverrideEvent.draft(date, title, LocalTime.of(startHour, startMinute),
                LocalTime.of(endHour, endMinute)).withId(id);
    }

    private static final class FakeDailyEventReader implements DailyEventReader {

        private List<DailyEvent> enabled = Collections.emptyList();
        private int getEnabledCalls;

        @Override
        public CompletableFuture<List<DailyEvent>> getAll() {
            return getEnabled();
        }

        @Override
        public CompletableFuture<List<DailyEvent>> getEnabled() {
            getEnabledCalls++;
            return CompletableFuture.completedFuture(enabled);
        }

        @Override
        public Cancellable observeAll(DataListener<List<DailyEvent>> listener) {
            return () -> {
            };
        }
    }

    private static final class FakeDateOverrideReader implements DateOverrideReader {

        private List<DateOverrideEvent> overrides = Collections.emptyList();
        private int getForDateCalls;

        @Override
        public CompletableFuture<List<DateOverrideEvent>> getForDate(LocalDate date) {
            getForDateCalls++;
            List<DateOverrideEvent> matching = new ArrayList<>();
            for (DateOverrideEvent override : overrides) {
                if (override.getDate().equals(date)) {
                    matching.add(override);
                }
            }
            return CompletableFuture.completedFuture(matching);
        }

        @Override
        public CompletableFuture<List<DateOverrideEvent>> getBetween(
                LocalDate startInclusive, LocalDate endInclusive) {
            List<DateOverrideEvent> matching = new ArrayList<>();
            for (DateOverrideEvent override : overrides) {
                if (!override.getDate().isBefore(startInclusive)
                        && !override.getDate().isAfter(endInclusive)) {
                    matching.add(override);
                }
            }
            return CompletableFuture.completedFuture(matching);
        }

        @Override
        public Cancellable observeForDate(LocalDate date,
                                          DataListener<List<DateOverrideEvent>> listener) {
            return () -> {
            };
        }
    }
}
