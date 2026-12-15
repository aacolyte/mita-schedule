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

public final class UpdateDailyEventUseCase {

    private final DailyEventWriter writer;
    private final ScheduleRefresher refresher;

    public UpdateDailyEventUseCase(@NonNull DailyEventWriter writer,
                                   @NonNull ScheduleRefresher refresher) {
        this.writer = Objects.requireNonNull(writer, "writer must not be null");
        this.refresher = Objects.requireNonNull(refresher, "refresher must not be null");
    }

    @NonNull
    public CompletableFuture<Void> execute(long id, @Nullable String title,
                                           @Nullable LocalTime startTime,
                                           @Nullable LocalTime endTime, boolean enabled) {
        final DailyEvent event;
        try {
            if (id <= 0L) {
                throw new IllegalArgumentException("id must be positive");
            }
            EventValidator.requireValidTitle(title);
            EventValidator.requireValidTimeRange(startTime, endTime);
            event = DailyEvent.draft(title, startTime, endTime, enabled).withId(id);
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
