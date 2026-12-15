package com.mita.schedule.domain.usecase.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.Reminder;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;
import com.mita.schedule.domain.resolver.UnionSubtractPolicy;
import com.mita.schedule.domain.scheduler.AlarmScheduler;
import com.mita.schedule.domain.scheduler.ScheduledAlarmRegistry;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.junit.Before;
import org.junit.Test;

public class RescheduleNotificationsUseCaseTest {

    private static final ZoneId ZONE = ZoneId.of("UTC");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZONE);
    private static final Clock MIDNIGHT_CLOCK =
            Clock.fixed(Instant.parse("2026-12-15T00:00:00Z"), ZONE);

    private FakeDailyEventReader dailyReader;
    private FakeDateOverrideReader overrideReader;
    private FakeAlarmScheduler scheduler;
    private FakeScheduledAlarmRegistry registry;
    private List<String> eventLog;
    private RescheduleNotificationsUseCase useCase;

    @Before
    public void setUp() {
        dailyReader = new FakeDailyEventReader();
        overrideReader = new FakeDateOverrideReader();
        eventLog = new ArrayList<>();
        scheduler = new FakeAlarmScheduler(eventLog);
        registry = new FakeScheduledAlarmRegistry(eventLog);
        useCase = newUseCase(CLOCK);
    }

    @Test
    public void pastTriggersAreSkipped() throws Exception {
        dailyReader.enabled = Arrays.asList(
                daily(1L, "Early", 8, 0, 9, 0),
                daily(2L, "Later", 11, 0, 12, 0));

        useCase.execute().get();

        assertFalse(scheduler.scheduledIds.contains("daily:1:" + TODAY));
        assertTrue(scheduler.scheduledIds.contains("daily:2:" + TODAY));
        assertTrue(scheduler.scheduledIds.contains("daily:1:" + TODAY.plusDays(1)));
    }

    @Test
    public void staleAlarmsAreCanceledBeforeNewSchedulesAndSavedAfterwards() throws Exception {
        registry.ids.add("stale:9:2026-12-15");
        dailyReader.enabled = Collections.singletonList(daily(1L, "Work", 11, 0, 12, 0));

        useCase.execute().get();

        assertEquals(1, scheduler.cancelAllCalls.size());
        assertEquals(Collections.singleton("stale:9:2026-12-15"),
                scheduler.cancelAllCalls.get(0));
        int cancelIndex = eventLog.indexOf("cancelAll");
        int scheduleIndex = eventLog.indexOf("schedule:daily:1:" + TODAY);
        int saveIndex = eventLog.indexOf("save");
        assertTrue(cancelIndex >= 0);
        assertTrue(scheduleIndex > cancelIndex);
        assertTrue(saveIndex > scheduleIndex);
        assertTrue(registry.ids.contains("daily:1:" + TODAY));
        assertFalse(registry.ids.contains("stale:9:2026-12-15"));
        assertEquals(scheduler.scheduledIds, registry.saved);
    }

    @Test
    public void dailyHorizonCoversThirtyDays() throws Exception {
        dailyReader.enabled = Collections.singletonList(daily(1L, "Daily", 0, 1, 0, 2));
        useCase = newUseCase(MIDNIGHT_CLOCK);

        useCase.execute().get();

        assertTrue(scheduler.scheduledIds.contains("daily:1:" + TODAY));
        assertTrue(scheduler.scheduledIds.contains("daily:1:" + TODAY.plusDays(30)));
        assertFalse(scheduler.scheduledIds.contains("daily:1:" + TODAY.plusDays(31)));
        assertEquals(31, scheduler.scheduledIds.size());
    }

    @Test
    public void overrideHorizonCoversThreeHundredSixtyFiveDays() throws Exception {
        LocalDate withinHorizon = TODAY.plusDays(200);
        LocalDate outsideHorizon = TODAY.plusDays(366);
        overrideReader.overrides = Arrays.asList(
                override(5L, withinHorizon, "Trip", 9, 0, 10, 0),
                override(6L, outsideHorizon, "TooFar", 9, 0, 10, 0));

        useCase.execute().get();

        assertTrue(scheduler.scheduledIds.contains("override:5:" + withinHorizon));
        assertFalse(scheduler.scheduledIds.contains("override:6:" + outsideHorizon));
    }

    @Test
    public void overrideInsideDailyHorizonIsScheduledWithStableId() throws Exception {
        dailyReader.enabled = Collections.singletonList(daily(1L, "Work", 9, 0, 17, 0));
        overrideReader.overrides = Collections.singletonList(
                override(2L, TODAY, "Call", 15, 0, 16, 0));

        useCase.execute().get();

        assertTrue(scheduler.scheduledIds.contains("override:2:" + TODAY));
        assertTrue(scheduler.scheduledIds.contains("daily:1:" + TODAY));
    }

    @Test
    public void disabledDailyEventsAreNotScheduled() throws Exception {
        dailyReader.enabled =
                Collections.singletonList(daily(1L, "Work", 11, 0, 12, 0, false));

        useCase.execute().get();

        assertTrue(scheduler.scheduledIds.isEmpty());
    }

    @Test
    public void emptyScheduleCancelsStaleAlarmsAndSavesEmptySet() throws Exception {
        registry.ids.add("stale:9:2026-12-15");

        useCase.execute().get();

        assertEquals(1, scheduler.cancelAllCalls.size());
        assertTrue(scheduler.scheduledIds.isEmpty());
        assertTrue(registry.ids.isEmpty());
        assertTrue(registry.saved.isEmpty());
    }

    @Test
    public void readerFailureLeavesRegistryUntouched() {
        registry.ids.add("stale:9:2026-12-15");
        IllegalStateException failure = new IllegalStateException("boom");
        dailyReader.failure = failure;

        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> useCase.execute().get());

        assertEquals(failure, thrown.getCause());
        assertTrue(scheduler.cancelAllCalls.isEmpty());
        assertTrue(registry.ids.contains("stale:9:2026-12-15"));
        assertEquals(0, scheduler.scheduleCalls.size());
    }

    private RescheduleNotificationsUseCase newUseCase(Clock clock) {
        return new RescheduleNotificationsUseCase(
                dailyReader,
                overrideReader,
                new EffectiveScheduleResolver(new UnionSubtractPolicy()),
                scheduler,
                registry,
                () -> clock);
    }

    private static LocalTime time(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    private static DailyEvent daily(long id, String title, int startHour, int startMinute,
                                    int endHour, int endMinute) {
        return daily(id, title, startHour, startMinute, endHour, endMinute, true);
    }

    private static DailyEvent daily(long id, String title, int startHour, int startMinute,
                                    int endHour, int endMinute, boolean enabled) {
        return DailyEvent.draft(title, time(startHour, startMinute), time(endHour, endMinute),
                enabled).withId(id);
    }

    private static DateOverrideEvent override(long id, LocalDate date, String title,
                                              int startHour, int startMinute,
                                              int endHour, int endMinute) {
        return DateOverrideEvent.draft(date, title, time(startHour, startMinute),
                time(endHour, endMinute)).withId(id);
    }

    private static <T> CompletableFuture<T> failedFuture(Throwable throwable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(throwable);
        return future;
    }

    private static final class FakeDailyEventReader implements DailyEventReader {

        private List<DailyEvent> enabled = Collections.emptyList();
        private RuntimeException failure;

        @Override
        public CompletableFuture<List<DailyEvent>> getAll() {
            return getEnabled();
        }

        @Override
        public CompletableFuture<List<DailyEvent>> getEnabled() {
            if (failure != null) {
                return failedFuture(failure);
            }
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

        @Override
        public CompletableFuture<List<DateOverrideEvent>> getForDate(LocalDate date) {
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

    private static final class FakeAlarmScheduler implements AlarmScheduler {

        private final List<String> eventLog;
        private final List<Reminder> scheduleCalls = new ArrayList<>();
        private final List<Collection<String>> cancelAllCalls = new ArrayList<>();
        private final Set<String> scheduledIds = new HashSet<>();

        private FakeAlarmScheduler(List<String> eventLog) {
            this.eventLog = eventLog;
        }

        @Override
        public void schedule(Reminder reminder) {
            scheduleCalls.add(reminder);
            scheduledIds.add(reminder.getReminderId());
            eventLog.add("schedule:" + reminder.getReminderId());
        }

        @Override
        public void cancel(String reminderId) {
            eventLog.add("cancel:" + reminderId);
        }

        @Override
        public void cancelAll(Collection<String> reminderIds) {
            cancelAllCalls.add(new HashSet<>(reminderIds));
            eventLog.add("cancelAll");
        }

        @Override
        public boolean canScheduleExactAlarms() {
            return true;
        }
    }

    private static final class FakeScheduledAlarmRegistry implements ScheduledAlarmRegistry {

        private final List<String> eventLog;
        private final Set<String> ids = new HashSet<>();
        private Set<String> saved = Collections.emptySet();

        private FakeScheduledAlarmRegistry(List<String> eventLog) {
            this.eventLog = eventLog;
        }

        @Override
        public Set<String> getScheduledReminderIds() {
            return new HashSet<>(ids);
        }

        @Override
        public void save(Set<String> reminderIds) {
            saved = new HashSet<>(reminderIds);
            ids.clear();
            ids.addAll(reminderIds);
            eventLog.add("save");
        }

        @Override
        public void clear() {
            ids.clear();
        }
    }
}
