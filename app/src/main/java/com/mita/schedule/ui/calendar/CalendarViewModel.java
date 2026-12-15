package com.mita.schedule.ui.calendar;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.mita.schedule.R;
import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.usecase.override.CreateDateOverrideUseCase;
import com.mita.schedule.domain.usecase.override.DeleteDateOverrideUseCase;
import com.mita.schedule.domain.usecase.override.UpdateDateOverrideUseCase;
import com.mita.schedule.domain.usecase.schedule.ObserveEffectiveDayUseCase;
import com.mita.schedule.domain.validation.ValidationException;
import com.mita.schedule.ui.common.UiEvent;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

public final class CalendarViewModel extends ViewModel {

    public static final class OverrideOperationResult {

        private final boolean success;
        @StringRes
        private final int messageResource;

        private OverrideOperationResult(boolean success, @StringRes int messageResource) {
            this.success = success;
            this.messageResource = messageResource;
        }

        @NonNull
        static OverrideOperationResult success() {
            return new OverrideOperationResult(true, 0);
        }

        @NonNull
        static OverrideOperationResult error(@StringRes int messageResource) {
            return new OverrideOperationResult(false, messageResource);
        }

        public boolean isSuccess() {
            return success;
        }

        @StringRes
        public int getMessageResource() {
            return messageResource;
        }
    }

    private final ObserveEffectiveDayUseCase observeEffectiveDayUseCase;
    private final CreateDateOverrideUseCase createDateOverrideUseCase;
    private final UpdateDateOverrideUseCase updateDateOverrideUseCase;
    private final DeleteDateOverrideUseCase deleteDateOverrideUseCase;
    private final Executor mainExecutor;

    private final MutableLiveData<LocalDate> selectedDate;
    private final MutableLiveData<DaySchedule> schedule;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(true);
    private final MutableLiveData<UiEvent<Integer>> messages = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<UiEvent<OverrideOperationResult>> overrideOperationResults =
            new MutableLiveData<>();

    private final Object stateLock = new Object();
    @Nullable
    private LocalDate currentDate;
    @Nullable
    private Cancellable observation;
    private long generation;
    private boolean cleared;
    private boolean operationInFlight;

    public CalendarViewModel(@NonNull ObserveEffectiveDayUseCase observeEffectiveDayUseCase,
                             @NonNull CreateDateOverrideUseCase createDateOverrideUseCase,
                             @NonNull UpdateDateOverrideUseCase updateDateOverrideUseCase,
                             @NonNull DeleteDateOverrideUseCase deleteDateOverrideUseCase,
                             @NonNull Supplier<Clock> clockSupplier,
                             @NonNull Executor mainExecutor) {
        this.observeEffectiveDayUseCase = Objects.requireNonNull(
                observeEffectiveDayUseCase, "observeEffectiveDayUseCase must not be null");
        this.createDateOverrideUseCase = Objects.requireNonNull(
                createDateOverrideUseCase, "createDateOverrideUseCase must not be null");
        this.updateDateOverrideUseCase = Objects.requireNonNull(
                updateDateOverrideUseCase, "updateDateOverrideUseCase must not be null");
        this.deleteDateOverrideUseCase = Objects.requireNonNull(
                deleteDateOverrideUseCase, "deleteDateOverrideUseCase must not be null");
        this.mainExecutor = Objects.requireNonNull(mainExecutor, "mainExecutor must not be null");
        Clock clock = Objects.requireNonNull(
                Objects.requireNonNull(clockSupplier, "clockSupplier must not be null").get(),
                "clock must not be null");
        LocalDate initialDate = LocalDate.now(clock);
        selectedDate = new MutableLiveData<>(initialDate);
        schedule = new MutableLiveData<>(
                new DaySchedule(initialDate, Collections.emptyList()));
        subscribe(initialDate);
    }

    @NonNull
    public LiveData<LocalDate> getSelectedDate() {
        return selectedDate;
    }

    @NonNull
    public LiveData<DaySchedule> getSchedule() {
        return schedule;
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
    public LiveData<UiEvent<OverrideOperationResult>> getOverrideOperationResults() {
        return overrideOperationResults;
    }

    public void setSelectedDate(@NonNull LocalDate date) {
        LocalDate safeDate = Objects.requireNonNull(date, "date must not be null");
        subscribe(safeDate);
    }

    public void createOverride(@NonNull LocalDate date,
                               @Nullable String title,
                               @Nullable LocalTime startTime,
                               @Nullable LocalTime endTime) {
        LocalDate safeDate = Objects.requireNonNull(date, "date must not be null");
        if (!beginOverrideOperation()) {
            return;
        }
        try {
            createDateOverrideUseCase.execute(safeDate, title, startTime, endTime)
                    .whenCompleteAsync((saved, throwable) -> finishOverrideOperation(throwable),
                            mainExecutor);
        } catch (RuntimeException throwable) {
            finishOverrideOperation(throwable);
        }
    }

    public void updateOverride(long id,
                               @NonNull LocalDate date,
                               @Nullable String title,
                               @Nullable LocalTime startTime,
                               @Nullable LocalTime endTime) {
        LocalDate safeDate = Objects.requireNonNull(date, "date must not be null");
        if (!beginOverrideOperation()) {
            return;
        }
        try {
            updateDateOverrideUseCase.execute(id, safeDate, title, startTime, endTime)
                    .whenCompleteAsync((ignored, throwable) -> finishOverrideOperation(throwable),
                            mainExecutor);
        } catch (RuntimeException throwable) {
            finishOverrideOperation(throwable);
        }
    }

    public void deleteOverride(long id) {
        deleteDateOverrideUseCase.execute(id)
                .whenCompleteAsync((ignored, throwable) -> postFailure(throwable), mainExecutor);
    }

    @Override
    protected void onCleared() {
        Cancellable toCancel;
        synchronized (stateLock) {
            cleared = true;
            generation++;
            toCancel = observation;
            observation = null;
        }
        if (toCancel != null) {
            toCancel.cancel();
        }
    }

    private void subscribe(@NonNull LocalDate date) {
        Cancellable previous;
        long token;
        synchronized (stateLock) {
            if (cleared || date.equals(currentDate)) {
                return;
            }
            currentDate = date;
            selectedDate.postValue(date);
            token = ++generation;
            schedule.postValue(new DaySchedule(date, Collections.emptyList()));
            loading.postValue(true);
            previous = observation;
            observation = null;
        }
        if (previous != null) {
            previous.cancel();
        }
        Cancellable next = observeEffectiveDayUseCase.execute(date, daySchedule -> {
            synchronized (stateLock) {
                if (cleared || generation != token) {
                    return;
                }
                schedule.postValue(daySchedule);
                loading.postValue(false);
            }
        });
        boolean cancelNext;
        synchronized (stateLock) {
            cancelNext = cleared || generation != token;
            if (!cancelNext) {
                observation = next;
            }
        }
        if (cancelNext) {
            next.cancel();
        }
    }

    private boolean beginOverrideOperation() {
        synchronized (stateLock) {
            if (cleared || operationInFlight) {
                return false;
            }
            operationInFlight = true;
        }
        saving.postValue(true);
        return true;
    }

    private void finishOverrideOperation(@Nullable Throwable throwable) {
        synchronized (stateLock) {
            if (cleared) {
                return;
            }
            operationInFlight = false;
        }
        saving.postValue(false);
        if (throwable == null) {
            overrideOperationResults.postValue(
                    new UiEvent<>(OverrideOperationResult.success()));
        } else {
            overrideOperationResults.postValue(
                    new UiEvent<>(OverrideOperationResult.error(
                            messageResourceForThrowable(throwable))));
        }
    }

    private void postFailure(@Nullable Throwable throwable) {
        if (throwable == null) {
            return;
        }
        messages.postValue(new UiEvent<>(messageResourceForThrowable(throwable)));
    }

    @StringRes
    private static int messageResourceForThrowable(@NonNull Throwable throwable) {
        Throwable cause = unwrap(throwable);
        if (cause instanceof ValidationException) {
            return messageResourceFor(((ValidationException) cause).getReason());
        }
        return R.string.error_generic;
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
}
