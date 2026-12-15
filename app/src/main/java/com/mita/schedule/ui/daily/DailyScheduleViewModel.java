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

import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

public final class DailyScheduleViewModel extends ViewModel {

    private final CreateDailyEventUseCase createDailyEventUseCase;
    private final UpdateDailyEventUseCase updateDailyEventUseCase;
    private final DeleteDailyEventUseCase deleteDailyEventUseCase;
    private final SetDailyEventEnabledUseCase setDailyEventEnabledUseCase;
    private final Executor mainExecutor;

    private final MutableLiveData<List<DailyEvent>> events =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<UiEvent<Integer>> messages = new MutableLiveData<>();

    private final Cancellable observation;

    public DailyScheduleViewModel(@NonNull ObserveDailyEventsUseCase observeDailyEventsUseCase,
                                  @NonNull CreateDailyEventUseCase createDailyEventUseCase,
                                  @NonNull UpdateDailyEventUseCase updateDailyEventUseCase,
                                  @NonNull DeleteDailyEventUseCase deleteDailyEventUseCase,
                                  @NonNull SetDailyEventEnabledUseCase setDailyEventEnabledUseCase,
                                  @NonNull Executor mainExecutor) {
        this.createDailyEventUseCase = Objects.requireNonNull(
                createDailyEventUseCase, "createDailyEventUseCase must not be null");
        this.updateDailyEventUseCase = Objects.requireNonNull(
                updateDailyEventUseCase, "updateDailyEventUseCase must not be null");
        this.deleteDailyEventUseCase = Objects.requireNonNull(
                deleteDailyEventUseCase, "deleteDailyEventUseCase must not be null");
        this.setDailyEventEnabledUseCase = Objects.requireNonNull(
                setDailyEventEnabledUseCase, "setDailyEventEnabledUseCase must not be null");
        this.mainExecutor = Objects.requireNonNull(mainExecutor, "mainExecutor must not be null");
        this.observation = Objects.requireNonNull(
                observeDailyEventsUseCase, "observeDailyEventsUseCase must not be null")
                .execute(events::postValue);
    }

    @NonNull
    public LiveData<List<DailyEvent>> getEvents() {
        return events;
    }

    @NonNull
    public LiveData<UiEvent<Integer>> getMessages() {
        return messages;
    }

    @NonNull
    public CompletableFuture<Void> createEvent(@Nullable String title,
                                               @Nullable LocalTime startTime,
                                               @Nullable LocalTime endTime) {
        return createDailyEventUseCase.execute(title, startTime, endTime)
                .thenAccept(saved -> {
                });
    }

    @NonNull
    public CompletableFuture<Void> updateEvent(long id, @Nullable String title,
                                               @Nullable LocalTime startTime,
                                               @Nullable LocalTime endTime,
                                               boolean enabled) {
        return updateDailyEventUseCase.execute(id, title, startTime, endTime, enabled);
    }

    public void deleteEvent(long id) {
        deleteDailyEventUseCase.execute(id)
                .whenCompleteAsync((ignored, throwable) -> postFailure(throwable), mainExecutor);
    }

    public void setEventEnabled(long id, boolean enabled) {
        setDailyEventEnabledUseCase.execute(id, enabled)
                .whenCompleteAsync((ignored, throwable) -> postFailure(throwable), mainExecutor);
    }

    private void postFailure(@Nullable Throwable throwable) {
        if (throwable == null) {
            return;
        }
        Throwable cause = unwrap(throwable);
        int messageResource;
        if (cause instanceof ValidationException) {
            messageResource = messageResourceFor(((ValidationException) cause).getReason());
        } else {
            messageResource = R.string.error_generic;
        }
        messages.postValue(new UiEvent<>(messageResource));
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
