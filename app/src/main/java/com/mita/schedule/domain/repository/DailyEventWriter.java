package com.mita.schedule.domain.repository;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.DailyEvent;

import java.util.concurrent.CompletableFuture;

public interface DailyEventWriter {

    @NonNull
    CompletableFuture<DailyEvent> create(@NonNull DailyEvent draft);

    @NonNull
    CompletableFuture<Void> update(@NonNull DailyEvent event);

    @NonNull
    CompletableFuture<Void> delete(long id);

    @NonNull
    CompletableFuture<Void> setEnabled(long id, boolean enabled);
}
