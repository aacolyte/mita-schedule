package com.mita.schedule.domain.usecase.override;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.repository.DateOverrideWriter;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class DeleteDateOverrideUseCase {

    private final DateOverrideWriter writer;
    private final ScheduleRefresher refresher;

    public DeleteDateOverrideUseCase(@NonNull DateOverrideWriter writer,
                                     @NonNull ScheduleRefresher refresher) {
        this.writer = Objects.requireNonNull(writer, "writer must not be null");
        this.refresher = Objects.requireNonNull(refresher, "refresher must not be null");
    }

    @NonNull
    public CompletableFuture<Void> execute(long id) {
        return writer.delete(id).thenRun(refresher::refreshAsync);
    }
}
