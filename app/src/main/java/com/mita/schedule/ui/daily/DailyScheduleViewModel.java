package com.mita.schedule.ui.daily;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.mita.schedule.R;
import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.usecase.daily.CreateDailyEventUseCase;
import com.mita.schedule.domain.usecase.daily.DeleteDailyEventUseCase;
import com.mita.schedule.domain.usecase.daily.ObserveDailyEventsUseCase;
import com.mita.schedule.domain.usecase.daily.SetDailyEventEnabledUseCase;
import com.mita.schedule.domain.usecase.daily.UpdateDailyEventUseCase;
import com.mita.schedule.domain.validation.ValidationException;
import com.mita.schedule.ui.common.UiEvent;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

public final class DailyScheduleViewModel extends ViewModel {

    public static final class OperationResult {

        private final boolean success;
        @StringRes
        private final int messageResource;

        private OperationResult(boolean success, @StringRes int messageResource) {
            this.success = success;
            this.messageResource = messageResource;
        }

        @NonNull
        static OperationResult success() {
            return new OperationResult(true, 0);
        }

        @NonNull
        static OperationResult error(@StringRes int messageResource) {
            return new OperationResult(false, messageResource);
        }

        public boolean isSuccess() {
            return success;
        }

        @StringRes
        public int getMessageResource() {
            return messageResource;
        }
    }

    /**
     * Immutable snapshot for the Daily header subtitle: the current date
     * (from the injected clock) and how many events are currently enabled.
     * Recomputed on every observed list emission, so toggling a switch or
     * adding/deleting an event updates the subtitle immediately.
     */
    public static final class HeaderState {

        private final LocalDate date;
        private final int activeTaskCount;

        public HeaderState(@NonNull LocalDate date, int activeTaskCount) {
            this.date = Objects.requireNonNull(date, "date must not be null");
            if (activeTaskCount < 0) {
                throw new IllegalArgumentException("activeTaskCount must not be negative");
            }
            this.activeTaskCount = activeTaskCount;
        }

        @NonNull
        public LocalDate getDate() {
            return date;
        }

        public int getActiveTaskCount() {
            return activeTaskCount;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof HeaderState)) {
                return false;
            }
            HeaderState other = (HeaderState) o;
            return activeTaskCount == other.activeTaskCount && date.equals(other.date);
        }

        @Override
        public int hashCode() {
            return Objects.hash(date, activeTaskCount);
        }

        @Override
        public String toString() {
            return "HeaderState{"
                    + "date=" + date
                    + ", activeTaskCount=" + activeTaskCount
                    + '}';
        }
    }

    private final CreateDailyEventUseCase createDailyEventUseCase;
    private final UpdateDailyEventUseCase updateDailyEventUseCase;
    private final DeleteDailyEventUseCase deleteDailyEventUseCase;
    private final SetDailyEventEnabledUseCase setDailyEventEnabledUseCase;
    private final Executor mainExecutor;

    private final MutableLiveData<List<DailyEvent>> events =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(true);
    private final MutableLiveData<UiEvent<Integer>> messages = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<UiEvent<OperationResult>> operationResults =
            new MutableLiveData<>();
    private final Supplier<Clock> clockSupplier;
    private final MutableLiveData<HeaderState> headerState;
    // Synchronous snapshot of the latest observed list. events.getValue()
    // only reflects dispatched postValue()s, so deriving the header count
    // from it in refreshHeaderState() could resurrect a stale count and
    // coalesce over a pending authoritative header emission.
    private final AtomicReference<List<DailyEvent>> latestEvents =
            new AtomicReference<>(Collections.emptyList());

    private final Object stateLock = new Object();
    private boolean operationInFlight;

    private final Cancellable observation;

    public DailyScheduleViewModel(@NonNull ObserveDailyEventsUseCase observeDailyEventsUseCase,
                                  @NonNull CreateDailyEventUseCase createDailyEventUseCase,
                                  @NonNull UpdateDailyEventUseCase updateDailyEventUseCase,
                                  @NonNull DeleteDailyEventUseCase deleteDailyEventUseCase,
                                  @NonNull SetDailyEventEnabledUseCase setDailyEventEnabledUseCase,
                                  @NonNull Supplier<Clock> clockSupplier,
                                  @NonNull Executor mainExecutor) {
        this.createDailyEventUseCase = Objects.requireNonNull(
                createDailyEventUseCase, "createDailyEventUseCase must not be null");
        this.updateDailyEventUseCase = Objects.requireNonNull(
                updateDailyEventUseCase, "updateDailyEventUseCase must not be null");
        this.deleteDailyEventUseCase = Objects.requireNonNull(
                deleteDailyEventUseCase, "deleteDailyEventUseCase must not be null");
        this.setDailyEventEnabledUseCase = Objects.requireNonNull(
                setDailyEventEnabledUseCase, "setDailyEventEnabledUseCase must not be null");
        this.clockSupplier = Objects.requireNonNull(
                clockSupplier, "clockSupplier must not be null");
        this.mainExecutor = Objects.requireNonNull(mainExecutor, "mainExecutor must not be null");
        this.headerState = new MutableLiveData<>(
                new HeaderState(today(), 0));
        this.observation = Objects.requireNonNull(
                observeDailyEventsUseCase, "observeDailyEventsUseCase must not be null")
                .execute(dailyEvents -> {
                    latestEvents.set(dailyEvents != null
                            ? dailyEvents : Collections.emptyList());
                    events.postValue(dailyEvents);
                    loading.postValue(false);
                    headerState.postValue(new HeaderState(
                            today(), DailyHeaderFormatter.countActiveTasks(dailyEvents)));
                });
    }

    @NonNull
    private LocalDate today() {
        Clock clock = Objects.requireNonNull(
                clockSupplier.get(), "clock must not be null");
        return LocalDate.now(clock);
    }

    @NonNull
    public LiveData<List<DailyEvent>> getEvents() {
        return events;
    }

    @NonNull
    public LiveData<Boolean> getLoading() {
        return loading;
    }

    @NonNull
    public LiveData<UiEvent<Integer>> getMessages() {
        return messages;
    }

    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    @NonNull
    public LiveData<UiEvent<OperationResult>> getOperationResults() {
        return operationResults;
    }

    @NonNull
    public LiveData<HeaderState> getHeaderState() {
        return headerState;
    }

    /**
     * Recomputes the header date from the clock (for example after the
     * screen becomes visible again on a later day) using the latest
     * observed events for the active-task count.
     */
    public void refreshHeaderState() {
        headerState.postValue(new HeaderState(
                today(), DailyHeaderFormatter.countActiveTasks(latestEvents.get())));
    }

    public void createEvent(@Nullable String title,
                            @Nullable LocalTime startTime,
                            @Nullable LocalTime endTime) {
        if (!beginOperation()) {
            return;
        }
        try {
            createDailyEventUseCase.execute(title, startTime, endTime)
                    .whenCompleteAsync((saved, throwable) -> finishOperation(throwable),
                            mainExecutor);
        } catch (RuntimeException throwable) {
            finishOperation(throwable);
        }
    }

    public void updateEvent(long id, @Nullable String title,
                            @Nullable LocalTime startTime,
                            @Nullable LocalTime endTime,
                            boolean enabled) {
        if (!beginOperation()) {
            return;
        }
        try {
            updateDailyEventUseCase.execute(id, title, startTime, endTime, enabled)
                    .whenCompleteAsync((ignored, throwable) -> finishOperation(throwable),
                            mainExecutor);
        } catch (RuntimeException throwable) {
            finishOperation(throwable);
        }
    }

    public void deleteEvent(long id) {
        deleteDailyEventUseCase.execute(id)
                .whenCompleteAsync((ignored, throwable) -> postFailure(throwable), mainExecutor);
    }

    public void setEventEnabled(long id, boolean enabled) {
        setDailyEventEnabledUseCase.execute(id, enabled)
                .whenCompleteAsync((ignored, throwable) -> postFailure(throwable), mainExecutor);
    }

    private boolean beginOperation() {
        synchronized (stateLock) {
            if (operationInFlight) {
                return false;
            }
            operationInFlight = true;
        }
        saving.postValue(true);
        return true;
    }

    private void finishOperation(@Nullable Throwable throwable) {
        synchronized (stateLock) {
            operationInFlight = false;
        }
        saving.postValue(false);
        if (throwable == null) {
            operationResults.postValue(new UiEvent<>(OperationResult.success()));
        } else {
            operationResults.postValue(new UiEvent<>(
                    OperationResult.error(messageResourceForThrowable(throwable))));
        }
    }

    @StringRes
    private static int messageResourceForThrowable(@NonNull Throwable throwable) {
        Throwable cause = unwrap(throwable);
        if (cause instanceof ValidationException) {
            return messageResourceFor(((ValidationException) cause).getReason());
        }
        return R.string.error_generic;
    }

    private void postFailure(@Nullable Throwable throwable) {
        if (throwable == null) {
            return;
        }
        messages.postValue(new UiEvent<>(messageResourceForThrowable(throwable)));
    }

    @NonNull
    static Throwable unwrap(@NonNull Throwable throwable) {
        if (throwable instanceof CompletionException && throwable.getCause() != null) {
            return throwable.getCause();
        }
        return throwable;
    }

    @StringRes
    public static int messageResourceFor(@NonNull ValidationException.Reason reason) {
        switch (reason) {
            case TITLE_REQUIRED:
                return R.string.error_title_required;
            case INVALID_TIME_RANGE:
                return R.string.error_invalid_time_range;
            default:
                return R.string.error_generic;
        }
    }

    @Override
    protected void onCleared() {
        observation.cancel();
    }
}
