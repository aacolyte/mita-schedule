package com.mita.schedule.domain.repository;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.DateOverrideEvent;

import java.util.concurrent.CompletableFuture;

public interface DateOverrideWriter {

    @NonNull
    CompletableFuture<DateOverrideEvent> create(@NonNull DateOverrideEvent draft);

    @NonNull
    CompletableFuture<Void> update(@NonNull DateOverrideEvent event);

    @NonNull
    CompletableFuture<Void> delete(long id);
}
