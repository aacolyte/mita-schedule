package com.mita.schedule.ui.daily;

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
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DailyEventWriter;
import com.mita.schedule.domain.usecase.daily.CreateDailyEventUseCase;
import com.mita.schedule.domain.usecase.daily.DeleteDailyEventUseCase;
import com.mita.schedule.domain.usecase.daily.ObserveDailyEventsUseCase;
import com.mita.schedule.domain.usecase.daily.SetDailyEventEnabledUseCase;
import com.mita.schedule.domain.usecase.daily.UpdateDailyEventUseCase;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class DailyScheduleViewModelTest {

    private FakeDailyEventReader dailyReader;
    private FakeDailyEventWriter dailyWriter;
    private final AtomicReference<Clock> clockRef = new AtomicReference<>(
            Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC));

    @Before
    public void setUp() {
        ArchTaskExecutor.getInstance().setDelegate(new DirectTaskExecutor());
        dailyReader = new FakeDailyEventReader();
        dailyWriter = new FakeDailyEventWriter();
    }

    @After
    public void tearDown() {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }

    @Test
    public void loadingStaysTrueUntilFirstEmissionThenPublishesEvents() {
        DailyScheduleViewModel viewModel = newViewModel();

        assertEquals(Boolean.TRUE, viewModel.getLoading().getValue());

        DailyEvent event = DailyEvent.draft(
                "Work", LocalTime.of(9, 0), LocalTime.of(10, 0), true).withId(1L);
        dailyReader.emit(List.of(event));

        assertEquals(Boolean.FALSE, viewModel.getLoading().getValue());
        assertEquals(List.of(event), viewModel.getEvents().getValue());
    }

    @Test
    public void headerStateUsesClockDateAndCountsEnabledEventsLive() {
        DailyScheduleViewModel viewModel = newViewModel();

        assertEquals(new DailyScheduleViewModel.HeaderState(
                        LocalDate.of(2026, 12, 16), 0),
                viewModel.getHeaderState().getValue());

        DailyEvent enabled = DailyEvent.draft(
                "Work", LocalTime.of(9, 0), LocalTime.of(10, 0), true).withId(1L);
        DailyEvent disabled = DailyEvent.draft(
                "Gym", LocalTime.of(18, 0), LocalTime.of(19, 0), false).withId(2L);
        dailyReader.emit(List.of(enabled, disabled));

        assertEquals(new DailyScheduleViewModel.HeaderState(
                        LocalDate.of(2026, 12, 16), 1),
                viewModel.getHeaderState().getValue());

        // Toggling the switch off is observed as a new list emission.
        dailyReader.emit(List.of(enabled.withEnabled(false), disabled));

        assertEquals(new DailyScheduleViewModel.HeaderState(
                        LocalDate.of(2026, 12, 16), 0),
                viewModel.getHeaderState().getValue());
    }

    @Test
    public void refreshHeaderStateRecomputesDateFromClock() {
        DailyScheduleViewModel viewModel = newViewModel();
        DailyEvent enabled = DailyEvent.draft(
                "Work", LocalTime.of(9, 0), LocalTime.of(10, 0), true).withId(1L);
        dailyReader.emit(List.of(enabled));

        clockRef.set(Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC));
        viewModel.refreshHeaderState();

        assertEquals(new DailyScheduleViewModel.HeaderState(
                        LocalDate.of(2026, 12, 17), 1),
                viewModel.getHeaderState().getValue());
    }

    @Test
    public void onClearedCancelsObservation() {
        DailyScheduleViewModel viewModel = newViewModel();

        viewModel.onCleared();

        assertTrue(dailyReader.subscription.cancelled);
    }

    @Test
    public void setEventEnabledDelegatesToWriter() {
        DailyScheduleViewModel viewModel = newViewModel();

        viewModel.setEventEnabled(3L, false);

        assertEquals(1, dailyWriter.enabledChanges.size());
        assertEquals(3L, dailyWriter.enabledChanges.get(0).id);
        assertEquals(Boolean.FALSE, dailyWriter.enabledChanges.get(0).enabled);
    }

    @Test
    public void createEventSuccessPublishesSuccessResultAndClearsSaving() {
        DailyScheduleViewModel viewModel = newViewModel();

        viewModel.createEvent("Work", LocalTime.of(9, 0), LocalTime.of(10, 0));

        DailyScheduleViewModel.OperationResult result =
                viewModel.getOperationResults().getValue().getContentIfNotHandled();
        assertNotNull(result);
        assertTrue(result.isSuccess());
        assertEquals(Boolean.FALSE, viewModel.getSaving().getValue());
    }

    @Test
    public void createEventInvalidInputPublishesErrorResultAndClearsSaving() {
        DailyScheduleViewModel viewModel = newViewModel();

        viewModel.createEvent("   ", LocalTime.of(9, 0), LocalTime.of(10, 0));

        DailyScheduleViewModel.OperationResult result =
                viewModel.getOperationResults().getValue().getContentIfNotHandled();
        assertNotNull(result);
        assertFalse(result.isSuccess());
        assertEquals(R.string.error_title_required, result.getMessageResource());
        assertEquals(Boolean.FALSE, viewModel.getSaving().getValue());
    }

    @Test
    public void deleteEventDelegatesToWriter() {
        DailyScheduleViewModel viewModel = newViewModel();

        viewModel.deleteEvent(5L);

        assertEquals(List.of(5L), dailyWriter.deletedIds);
    }

    private DailyScheduleViewModel newViewModel() {
        return new DailyScheduleViewModel(
                new ObserveDailyEventsUseCase(dailyReader),
                new CreateDailyEventUseCase(dailyWriter, () -> {
                }),
                new UpdateDailyEventUseCase(dailyWriter, () -> {
                }),
                new DeleteDailyEventUseCase(dailyWriter, () -> {
                }),
                new SetDailyEventEnabledUseCase(dailyWriter, () -> {
                }),
                clockRef::get,
                Runnable::run);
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

    private static final class EnabledChange {

        private final long id;
        private final boolean enabled;

        private EnabledChange(long id, boolean enabled) {
            this.id = id;
            this.enabled = enabled;
        }
    }

    private static final class FakeDailyEventReader implements DailyEventReader {

        private DataListener<List<DailyEvent>> listener;
        private Subscription subscription;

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
            this.listener = listener;
            subscription = new Subscription();
            return subscription;
        }

        private void emit(List<DailyEvent> events) {
            assertNotNull(listener);
            listener.onData(events);
        }
    }

    private static final class FakeDailyEventWriter implements DailyEventWriter {

        private final List<Long> deletedIds = new ArrayList<>();
        private final List<EnabledChange> enabledChanges = new ArrayList<>();

        @NonNull
        @Override
        public CompletableFuture<DailyEvent> create(@NonNull DailyEvent draft) {
            return CompletableFuture.completedFuture(draft.withId(1L));
        }

        @NonNull
        @Override
        public CompletableFuture<Void> update(@NonNull DailyEvent event) {
            return CompletableFuture.completedFuture(null);
        }

        @NonNull
        @Override
        public CompletableFuture<Void> delete(long id) {
            deletedIds.add(id);
            return CompletableFuture.completedFuture(null);
        }

        @NonNull
        @Override
        public CompletableFuture<Void> setEnabled(long id, boolean enabled) {
            enabledChanges.add(new EnabledChange(id, enabled));
            return CompletableFuture.completedFuture(null);
        }
    }
}
