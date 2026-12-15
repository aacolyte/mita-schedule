package com.mita.schedule.domain.usecase.override;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.repository.DateOverrideWriter;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;
import com.mita.schedule.domain.validation.EventValidator;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class CreateDateOverrideUseCase {

    private final DateOverrideWriter writer;
    private final ScheduleRefresher refresher;

    public CreateDateOverrideUseCase(@NonNull DateOverrideWriter writer,
                                     @NonNull ScheduleRefresher refresher) {
        this.writer = Objects.requireNonNull(writer, "writer must not be null");
        this.refresher = Objects.requireNonNull(refresher, "refresher must not be null");
    }

    @NonNull
    public CompletableFuture<DateOverrideEvent> execute(@Nullable LocalDate date,
                                                        @Nullable String title,
                                                        @Nullable LocalTime startTime,
                                                        @Nullable LocalTime endTime) {
        final DateOverrideEvent draft;
        try {
            Objects.requireNonNull(date, "date must not be null");
            EventValidator.requireValidTitle(title);
            EventValidator.requireValidTimeRange(startTime, endTime);
            draft = DateOverrideEvent.draft(date, title, startTime, endTime);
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
