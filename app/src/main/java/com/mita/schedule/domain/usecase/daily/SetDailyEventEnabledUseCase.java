package com.mita.schedule.domain.usecase.daily;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.repository.DailyEventWriter;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class SetDailyEventEnabledUseCase {

    private final DailyEventWriter writer;
    private final ScheduleRefresher refresher;

    public SetDailyEventEnabledUseCase(@NonNull DailyEventWriter writer,
                                       @NonNull ScheduleRefresher refresher) {
        this.writer = Objects.requireNonNull(writer, "writer must not be null");
        this.refresher = Objects.requireNonNull(refresher, "refresher must not be null");
    }

    @NonNull
    public CompletableFuture<Void> execute(long id, boolean enabled) {
        return writer.setEnabled(id, enabled).thenRun(refresher::refreshAsync);
    }
}
