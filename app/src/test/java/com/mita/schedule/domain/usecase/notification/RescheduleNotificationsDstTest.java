package com.mita.schedule.domain.usecase.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import org.junit.Test;

/**
 * DST behavior of the reschedule pipeline (architecture edge case 14): wall
 * clock times are stored, so the reminder keeps the local trigger time and
 * {@code LocalDateTime.atZone} resolves gaps / overlaps in the standard way.
 */
public class RescheduleNotificationsDstTest {

    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final ZoneId UTC = ZoneId.of("UTC");

    @Test
    public void springForwardGapTimeShiftsForwardByTheGap() throws Exception {
        // 2026-03-08 is the US spring-forward day: 02:00 EST jumps to 03:00 EDT.
        Clock clock = Clock.fixed(Instant.parse("2026-03-08T05:00:00Z"), NEW_YORK);
        FakeAlarmScheduler scheduler = new FakeAlarmScheduler();
        RescheduleNotificationsUseCase useCase = newUseCase(clock, scheduler,
                Collections.singletonList(
                        daily(7L, 2, 30, 3, 30)));

        useCase.execute().get();

        Reminder gapDay = scheduler.find("daily:7:2026-03-08");
        assertNotNull(gapDay);
        assertEquals(LocalDateTime.of(2026, 3, 8, 2, 30), gapDay.getTriggerAt());
        // Nonexistent 02:30 shifts forward by the 1-hour gap to 03:30 EDT.
        assertEquals(Instant.parse("2026-03-08T07:30:00Z"),
                gapDay.getTriggerAt().atZone(NEW_YORK).toInstant());
        // The next day the same wall time is a plain EDT (UTC-4) trigger.
        Reminder nextDay = scheduler.find("daily:7:2026-03-09");
        assertNotNull(nextDay);
        assertEquals(Instant.parse("2026-03-09T06:30:00Z"),
                nextDay.getTriggerAt().atZone(NEW_YORK).toInstant());
    }

    @Test
    public void fallBackAmbiguousTimeUsesEarlierOffset() throws Exception {
        // 2026-11-01 is the US fall-back day: 01:30 occurs twice (EDT then EST).
        Clock clock = Clock.fixed(Instant.parse("2026-11-01T04:00:00Z"), NEW_YORK);
        FakeAlarmScheduler scheduler = new FakeAlarmScheduler();
        RescheduleNotificationsUseCase useCase = newUseCase(clock, scheduler,
                Collections.singletonList(
                        daily(3L, 1, 30, 2, 30)));

        useCase.execute().get();

        Reminder ambiguousDay = scheduler.find("daily:3:2026-11-01");
        assertNotNull(ambiguousDay);
        assertEquals(LocalDateTime.of(2026, 11, 1, 1, 30), ambiguousDay.getTriggerAt());
        // Earlier offset (EDT, UTC-4) wins for the ambiguous wall time.
        assertEquals(Instant.parse("2026-11-01T05:30:00Z"),
                ambiguousDay.getTriggerAt().atZone(NEW_YORK).toInstant());
        // The next day runs on standard time (UTC-5).
        Reminder nextDay = scheduler.find("daily:3:2026-11-02");
        assertNotNull(nextDay);
        assertEquals(Instant.parse("2026-11-02T06:30:00Z"),
                nextDay.getTriggerAt().atZone(NEW_YORK).toInstant());
    }

    @Test
    public void sameWallClockEventMapsToDifferentInstantsPerZone() throws Exception {
        List<DailyEvent> dailyEvents = Collections.singletonList(daily(1L, 9, 0, 10, 0));

        FakeAlarmScheduler utcScheduler = new FakeAlarmScheduler();
        newUseCase(Clock.fixed(Instant.parse("2026-12-15T00:00:00Z"), UTC),
                utcScheduler, dailyEvents).execute().get();
        FakeAlarmScheduler newYorkScheduler = new FakeAlarmScheduler();
        newUseCase(Clock.fixed(Instant.parse("2026-12-15T05:00:00Z"), NEW_YORK),
                newYorkScheduler, dailyEvents).execute().get();

        Reminder utcReminder = utcScheduler.find("daily:1:2026-12-15");
        Reminder newYorkReminder = newYorkScheduler.find("daily:1:2026-12-15");
        assertNotNull(utcReminder);
        assertNotNull(newYorkReminder);
        assertEquals(utcReminder.getTriggerAt(), newYorkReminder.getTriggerAt());
        assertEquals(Instant.parse("2026-12-15T09:00:00Z"),
                utcReminder.getTriggerAt().atZone(UTC).toInstant());
        assertEquals(Instant.parse("2026-12-15T14:00:00Z"),
                newYorkReminder.getTriggerAt().atZone(NEW_YORK).toInstant());
    }

    @Test
    public void triggerExactlyNowIsSkippedButNextDayIsScheduled() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), UTC);
        FakeAlarmScheduler scheduler = new FakeAlarmScheduler();
        RescheduleNotificationsUseCase useCase = newUseCase(clock, scheduler,
                Collections.singletonList(daily(9L, 10, 0, 11, 0)));

        useCase.execute().get();

        assertFalse(scheduler.scheduledIds.contains("daily:9:2026-12-15"));
        assertTrue(scheduler.scheduledIds.contains("daily:9:2026-12-16"));
    }

    private static RescheduleNotificationsUseCase newUseCase(
            Clock clock, FakeAlarmScheduler scheduler, List<DailyEvent> dailyEvents) {
        return new RescheduleNotificationsUseCase(
                new FakeDailyEventReader(dailyEvents),
                new FakeDateOverrideReader(),
                new EffectiveScheduleResolver(new UnionSubtractPolicy()),
                scheduler,
                new InMemoryScheduledAlarmRegistry(),
                () -> clock);
    }

    private static DailyEvent daily(long id, int startHour, int startMinute,
                                    int endHour, int endMinute) {
        return DailyEvent.draft("Event", LocalTime.of(startHour, startMinute),
                LocalTime.of(endHour, endMinute), true).withId(id);
    }

    private static final class FakeDailyEventReader implements DailyEventReader {

        private final List<DailyEvent> enabled;

        private FakeDailyEventReader(List<DailyEvent> enabled) {
            this.enabled = enabled;
        }

        @Override
        public CompletableFuture<List<DailyEvent>> getAll() {
            return getEnabled();
        }

        @Override
        public CompletableFuture<List<DailyEvent>> getEnabled() {
            return CompletableFuture.completedFuture(enabled);
        }

        @Override
        public Cancellable observeAll(DataListener<List<DailyEvent>> listener) {
            return () -> {
            };
        }
    }

    private static final class FakeDateOverrideReader implements DateOverrideReader {

        @Override
        public CompletableFuture<List<DateOverrideEvent>> getForDate(LocalDate date) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        @Override
        public CompletableFuture<List<DateOverrideEvent>> getBetween(
                LocalDate startInclusive, LocalDate endInclusive) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        @Override
        public Cancellable observeForDate(LocalDate date,
                                          DataListener<List<DateOverrideEvent>> listener) {
            return () -> {
            };
        }
    }

    private static final class FakeAlarmScheduler implements AlarmScheduler {

        private final List<Reminder> scheduled = new ArrayList<>();
        private final Set<String> scheduledIds = new HashSet<>();

        @Override
        public void schedule(Reminder reminder) {
            scheduled.add(reminder);
            scheduledIds.add(reminder.getReminderId());
        }

        @Override
        public void cancel(String reminderId) {
        }

        @Override
        public void cancelAll(Collection<String> reminderIds) {
        }

        @Override
        public boolean canScheduleExactAlarms() {
            return true;
        }

        private Reminder find(String reminderId) {
            for (Reminder reminder : scheduled) {
                if (reminder.getReminderId().equals(reminderId)) {
                    return reminder;
                }
            }
            return null;
        }
    }

    private static final class InMemoryScheduledAlarmRegistry implements ScheduledAlarmRegistry {

        private final Set<String> ids = new HashSet<>();

        @Override
        public Set<String> getScheduledReminderIds() {
            return new HashSet<>(ids);
        }

        @Override
        public void save(Set<String> reminderIds) {
            ids.clear();
            ids.addAll(reminderIds);
        }

        @Override
        public void clear() {
            ids.clear();
        }
    }
}
