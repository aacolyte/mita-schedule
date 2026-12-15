package com.mita.schedule.data.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import com.mita.schedule.data.executors.AppExecutors;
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
import com.mita.schedule.domain.usecase.notification.RescheduleNotificationsUseCase;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * Verifies the serialization contract of {@link ScheduleRefresherImpl}: a
 * second refresh must not start (no interleaved cancel/schedule pairs) while
 * the previous refresh is still in flight.
 */
public class ScheduleRefresherImplTest {

    private ExecutorService ioExecutor;
    private ExecutorService alarmExecutor;
    private GatedDailyEventReader dailyReader;
    private FakeAlarmScheduler scheduler;
    private ScheduleRefresherImpl refresher;

    @Before
    public void setUp() {
        ioExecutor = Executors.newFixedThreadPool(2);
        alarmExecutor = Executors.newSingleThreadExecutor();
        AppExecutors executors = new AppExecutors(ioExecutor, Runnable::run, alarmExecutor);
        dailyReader = new GatedDailyEventReader();
        scheduler = new FakeAlarmScheduler();
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneId.of("UTC"));
        RescheduleNotificationsUseCase useCase = new RescheduleNotificationsUseCase(
                dailyReader,
                new FakeDateOverrideReader(),
                new EffectiveScheduleResolver(new UnionSubtractPolicy()),
                scheduler,
                new InMemoryScheduledAlarmRegistry(),
                () -> clock);
        refresher = new ScheduleRefresherImpl(useCase, executors);
    }

    @After
    public void tearDown() {
        ioExecutor.shutdownNow();
        alarmExecutor.shutdownNow();
    }

    @Test
    public void secondRefreshDoesNotStartWhileFirstIsInFlight() throws Exception {
        refresher.refreshAsync();
        refresher.refreshAsync();

        assertTrueAwait("first refresh to reach the daily reader",
                () -> dailyReader.getEnabledCalls.get() >= 1);
        // Give a buggy implementation a chance to start the second run early;
        // the gate keeps the first run in flight, so the count must stay at 1.
        Thread.sleep(250L);
        assertEquals(1, dailyReader.getEnabledCalls.get());
        assertEquals(0, scheduler.cancelAllCalls.get());

        dailyReader.firstGate.complete(Collections.emptyList());

        assertTrueAwait("second refresh to run after the first completes",
                () -> scheduler.cancelAllCalls.get() >= 2);
        assertEquals(2, dailyReader.getEnabledCalls.get());
    }

    @Test
    public void singleRefreshExecutesOnce() throws Exception {
        refresher.refreshAsync();

        assertTrueAwait("first refresh to start", () -> dailyReader.getEnabledCalls.get() >= 1);
        dailyReader.firstGate.complete(Collections.emptyList());

        assertTrueAwait("refresh to cancel stale alarms",
                () -> scheduler.cancelAllCalls.get() >= 1);
        assertEquals(1, dailyReader.getEnabledCalls.get());
        assertEquals(1, scheduler.cancelAllCalls.get());
    }

    private static void assertTrueAwait(String description, BooleanSupplier condition)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(10L);
        }
        fail("Timed out waiting for: " + description);
    }

    /**
     * Returns an incomplete future from the first {@code getEnabled()} call and
     * already-completed empty lists afterwards.
     */
    private static final class GatedDailyEventReader implements DailyEventReader {

        private final CompletableFuture<List<DailyEvent>> firstGate = new CompletableFuture<>();
        private final AtomicInteger getEnabledCalls = new AtomicInteger();

        @Override
        public CompletableFuture<List<DailyEvent>> getAll() {
            return getEnabled();
        }

        @Override
        public CompletableFuture<List<DailyEvent>> getEnabled() {
            if (getEnabledCalls.getAndIncrement() == 0) {
                return firstGate;
            }
            return CompletableFuture.completedFuture(Collections.emptyList());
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

        private final AtomicInteger cancelAllCalls = new AtomicInteger();

        @Override
        public void schedule(Reminder reminder) {
        }

        @Override
        public void cancel(String reminderId) {
        }

        @Override
        public void cancelAll(Collection<String> reminderIds) {
            cancelAllCalls.incrementAndGet();
        }

        @Override
        public boolean canScheduleExactAlarms() {
            return true;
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
