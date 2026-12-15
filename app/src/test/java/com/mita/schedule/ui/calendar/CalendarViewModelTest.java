package com.mita.schedule.ui.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;

import com.mita.schedule.R;
import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.repository.DateOverrideWriter;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;
import com.mita.schedule.domain.resolver.UnionSubtractPolicy;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;
import com.mita.schedule.domain.usecase.override.CreateDateOverrideUseCase;
import com.mita.schedule.domain.usecase.override.DeleteDateOverrideUseCase;
import com.mita.schedule.domain.usecase.override.UpdateDateOverrideUseCase;
import com.mita.schedule.domain.usecase.schedule.ObserveEffectiveDayUseCase;
import com.mita.schedule.ui.calendar.CalendarViewModel.OverrideOperationResult;
import com.mita.schedule.ui.common.UiEvent;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class CalendarViewModelTest {

    private static final LocalDate INITIAL_DATE = LocalDate.of(2026, 12, 15);
    private static final LocalDate NEXT_DATE = LocalDate.of(2026, 12, 16);

    private FakeDailyEventReader dailyReader;
    private FakeDateOverrideReader overrideReader;
    private FakeDateOverrideWriter overrideWriter;

    @Before
    public void setUp() {
        ArchTaskExecutor.getInstance().setDelegate(new DirectTaskExecutor());
        dailyReader = new FakeDailyEventReader();
        overrideReader = new FakeDateOverrideReader();
        overrideWriter = new FakeDateOverrideWriter();
    }

    @After
    public void tearDown() {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }

    @Test
    public void initialDateUsesClockAndLoadingEndsOnFirstEmission() {
        CalendarViewModel viewModel = newViewModel();

        assertEquals(INITIAL_DATE, viewModel.getSelectedDate().getValue());
        assertEquals(Boolean.TRUE, viewModel.getLoading().getValue());

        emitInitialSchedule();

        assertEquals(Boolean.FALSE, viewModel.getLoading().getValue());
        DaySchedule schedule = viewModel.getSchedule().getValue();
        assertNotNull(schedule);
        assertEquals(INITIAL_DATE, schedule.getDate());
        assertEquals(3, schedule.getEvents().size());
    }

    @Test
    public void dateChangeCancelsPreviousSubscriptionAndIgnoresStaleEmission() {
        CalendarViewModel viewModel = newViewModel();
        emitInitialSchedule();
        DataListener<List<DailyEvent>> staleDailyListener = dailyReader.listeners.get(0);
        DataListener<List<DateOverrideEvent>> staleOverrideListener =
                overrideReader.listenersByDate.get(INITIAL_DATE).get(0);

        viewModel.setSelectedDate(NEXT_DATE);

        assertEquals(NEXT_DATE, viewModel.getSelectedDate().getValue());
        assertEquals(Boolean.TRUE, viewModel.getLoading().getValue());
        assertTrue(dailyReader.subscriptions.get(0).cancelled);
        assertFalse(dailyReader.subscriptions.get(1).cancelled);
        assertTrue(overrideReader.subscriptionsByDate.get(INITIAL_DATE).get(0).cancelled);
        assertFalse(overrideReader.subscriptionsByDate.get(NEXT_DATE).get(0).cancelled);

        staleDailyListener.onData(List.of(
                DailyEvent.draft("Stale", LocalTime.of(8, 0), LocalTime.of(9, 0), true).withId(99)));
        staleOverrideListener.onData(List.of(
                DateOverrideEvent.draft(INITIAL_DATE, "Stale", LocalTime.of(8, 0),
                        LocalTime.of(9, 0)).withId(99)));

        DaySchedule schedule = viewModel.getSchedule().getValue();
        assertNotNull(schedule);
        assertEquals(NEXT_DATE, schedule.getDate());
        assertTrue(schedule.isEmpty());
        assertEquals(Boolean.TRUE, viewModel.getLoading().getValue());

        dailyReader.listeners.get(1).onData(List.of());
        overrideReader.listenersByDate.get(NEXT_DATE).get(0).onData(List.of());

        assertEquals(Boolean.FALSE, viewModel.getLoading().getValue());
    }

    @Test
    public void selectingSameDateDoesNotResubscribe() {
        CalendarViewModel viewModel = newViewModel();

        viewModel.setSelectedDate(INITIAL_DATE);

        assertEquals(1, dailyReader.listeners.size());
        assertEquals(1, overrideReader.listenersByDate.get(INITIAL_DATE).size());
    }

    @Test
    public void onClearedCancelsObservation() {
        CalendarViewModel viewModel = newViewModel();

        viewModel.onCleared();

        assertTrue(dailyReader.subscriptions.get(0).cancelled);
        assertTrue(overrideReader.subscriptionsByDate.get(INITIAL_DATE).get(0).cancelled);
    }

    @Test
    public void createOverrideSuccessPublishesResult() {
        CalendarViewModel viewModel = newViewModel();

        viewModel.createOverride(INITIAL_DATE, "Dentist", LocalTime.of(15, 0), LocalTime.of(16, 0));

        assertEquals(1, overrideWriter.created.size());
        assertEquals(Boolean.FALSE, viewModel.getSaving().getValue());
        OverrideOperationResult result = operationResult(viewModel);
        assertTrue(result.isSuccess());
    }

    @Test
    public void createOverrideInvalidTimePublishesError() {
        CalendarViewModel viewModel = newViewModel();

        viewModel.createOverride(INITIAL_DATE, "Dentist", LocalTime.of(16, 0), LocalTime.of(15, 0));

        assertEquals(0, overrideWriter.created.size());
        assertEquals(Boolean.FALSE, viewModel.getSaving().getValue());
        OverrideOperationResult result = operationResult(viewModel);
        assertFalse(result.isSuccess());
        assertEquals(R.string.error_invalid_time_range, result.getMessageResource());
    }

    private CalendarViewModel newViewModel() {
        ScheduleRefresher refresher = () -> {
        };
        ObserveEffectiveDayUseCase observeEffectiveDay = new ObserveEffectiveDayUseCase(
                dailyReader, overrideReader, new EffectiveScheduleResolver(new UnionSubtractPolicy()));
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC);
        return new CalendarViewModel(
                observeEffectiveDay,
                new CreateDateOverrideUseCase(overrideWriter, refresher),
                new UpdateDateOverrideUseCase(overrideWriter, refresher),
                new DeleteDateOverrideUseCase(overrideWriter, refresher),
                () -> clock,
                Runnable::run);
    }

    private void emitInitialSchedule() {
        dailyReader.listeners.get(0).onData(List.of(
                DailyEvent.draft("Work", LocalTime.of(9, 0), LocalTime.of(17, 0), true).withId(1)));
        List<DateOverrideEvent> overrides = List.of(
                DateOverrideEvent.draft(INITIAL_DATE, "Lunch", LocalTime.of(12, 0),
                        LocalTime.of(13, 0)).withId(7));
        Objects.requireNonNull(overrideReader.listenersByDate.get(INITIAL_DATE))
                .get(0)
                .onData(overrides);
    }

    private static OverrideOperationResult operationResult(CalendarViewModel viewModel) {
        UiEvent<OverrideOperationResult> event = viewModel.getOverrideOperationResults().getValue();
        assertNotNull(event);
        OverrideOperationResult result = event.getContentIfNotHandled();
        assertNotNull(result);
        return result;
    }

    private static final class DirectTaskExecutor extends TaskExecutor {

        @Override
        public void executeOnDiskIO(@NonNull Runnable runnable) {
            runnable.run();
        }

        @Override
        public void postToMainThread(@NonNull Runnable runnable) {
            runnable.run();
        }

        @Override
        public boolean isMainThread() {
            return true;
        }
    }

    private static final class Subscription implements Cancellable {

        private boolean cancelled;

        @Override
        public void cancel() {
            cancelled = true;
        }
    }

    private static final class FakeDailyEventReader implements DailyEventReader {

        private final List<DataListener<List<DailyEvent>>> listeners = new ArrayList<>();
        private final List<Subscription> subscriptions = new ArrayList<>();

        @NonNull
        @Override
        public CompletableFuture<List<DailyEvent>> getAll() {
            return CompletableFuture.completedFuture(List.of());
        }

        @NonNull
        @Override
        public CompletableFuture<List<DailyEvent>> getEnabled() {
            return CompletableFuture.completedFuture(List.of());
        }

        @NonNull
        @Override
        public Cancellable observeAll(@NonNull DataListener<List<DailyEvent>> listener) {
            listeners.add(listener);
            Subscription subscription = new Subscription();
            subscriptions.add(subscription);
            return subscription;
        }
    }

    private static final class FakeDateOverrideReader implements DateOverrideReader {

        private final Map<LocalDate, List<DataListener<List<DateOverrideEvent>>>> listenersByDate =
                new HashMap<>();
        private final Map<LocalDate, List<Subscription>> subscriptionsByDate = new HashMap<>();

        @NonNull
        @Override
        public CompletableFuture<List<DateOverrideEvent>> getForDate(@NonNull LocalDate date) {
            return CompletableFuture.completedFuture(List.of());
        }

        @NonNull
        @Override
        public CompletableFuture<List<DateOverrideEvent>> getBetween(
                @NonNull LocalDate startInclusive, @NonNull LocalDate endInclusive) {
            return CompletableFuture.completedFuture(List.of());
        }

        @NonNull
        @Override
        public Cancellable observeForDate(@NonNull LocalDate date,
                                          @NonNull DataListener<List<DateOverrideEvent>> listener) {
            listenersByDate.computeIfAbsent(date, ignored -> new ArrayList<>()).add(listener);
            Subscription subscription = new Subscription();
            subscriptionsByDate.computeIfAbsent(date, ignored -> new ArrayList<>())
                    .add(subscription);
            return subscription;
        }
    }

    private static final class FakeDateOverrideWriter implements DateOverrideWriter {

        private final List<DateOverrideEvent> created = new ArrayList<>();
        private final List<DateOverrideEvent> updated = new ArrayList<>();
        private final List<Long> deleted = new ArrayList<>();

        @NonNull
        @Override
        public CompletableFuture<DateOverrideEvent> create(@NonNull DateOverrideEvent draft) {
            created.add(draft);
            return CompletableFuture.completedFuture(draft.withId(42L));
        }

        @NonNull
        @Override
        public CompletableFuture<Void> update(@NonNull DateOverrideEvent event) {
            updated.add(event);
            return CompletableFuture.completedFuture(null);
        }

        @NonNull
        @Override
        public CompletableFuture<Void> delete(long id) {
            deleted.add(id);
            return CompletableFuture.completedFuture(null);
        }
    }
}
