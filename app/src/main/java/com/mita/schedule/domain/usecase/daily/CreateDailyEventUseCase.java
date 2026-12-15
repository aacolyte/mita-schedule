package com.mita.schedule.domain.usecase.daily;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.repository.DailyEventWriter;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;
import com.mita.schedule.domain.validation.EventValidator;

import java.time.LocalTime;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class CreateDailyEventUseCase {

    private final DailyEventWriter writer;
    private final ScheduleRefresher refresher;

    public CreateDailyEventUseCase(@NonNull DailyEventWriter writer,
                                   @NonNull ScheduleRefresher refresher) {
        this.writer = Objects.requireNonNull(writer, "writer must not be null");
        this.refresher = Objects.requireNonNull(refresher, "refresher must not be null");
    }

    @NonNull
    public CompletableFuture<DailyEvent> execute(@Nullable String title,
                                                 @Nullable LocalTime startTime,
                                                 @Nullable LocalTime endTime) {
        final DailyEvent draft;
        try {
            EventValidator.requireValidTitle(title);
            EventValidator.requireValidTimeRange(startTime, endTime);
            draft = DailyEvent.draft(title, startTime, endTime, true);
        } catch (RuntimeException e) {
            return failedFuture(e);
        }
        return writer.create(draft)
                .thenApply(saved -> {
                    refresher.refreshAsync();
                    return saved;
                });
    }

    @NonNull
    private static <T> CompletableFuture<T> failedFuture(@NonNull Throwable throwable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(throwable);
        return future;
    }
}
