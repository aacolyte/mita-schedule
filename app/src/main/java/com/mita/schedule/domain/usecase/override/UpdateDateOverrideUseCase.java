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

public final class UpdateDateOverrideUseCase {

    private final DateOverrideWriter writer;
    private final ScheduleRefresher refresher;

    public UpdateDateOverrideUseCase(@NonNull DateOverrideWriter writer,
                                     @NonNull ScheduleRefresher refresher) {
        this.writer = Objects.requireNonNull(writer, "writer must not be null");
        this.refresher = Objects.requireNonNull(refresher, "refresher must not be null");
    }

    @NonNull
    public CompletableFuture<Void> execute(long id, @Nullable LocalDate date,
                                           @Nullable String title,
                                           @Nullable LocalTime startTime,
                                           @Nullable LocalTime endTime) {
        final DateOverrideEvent event;
        try {
            if (id <= 0L) {
                throw new IllegalArgumentException("id must be positive");
            }
            Objects.requireNonNull(date, "date must not be null");
            EventValidator.requireValidTitle(title);
            EventValidator.requireValidTimeRange(startTime, endTime);
            event = DateOverrideEvent.draft(date, title, startTime, endTime).withId(id);
        } catch (RuntimeException e) {
            return failedFuture(e);
        }
        return writer.update(event).thenRun(refresher::refreshAsync);
    }

    @NonNull
    private static <T> CompletableFuture<T> failedFuture(@NonNull Throwable throwable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(throwable);
        return future;
    }
}
