package com.mita.schedule.domain.repository;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DailyEvent;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface DailyEventReader {

    @NonNull
    CompletableFuture<List<DailyEvent>> getAll();

    @NonNull
    CompletableFuture<List<DailyEvent>> getEnabled();

    @NonNull
    Cancellable observeAll(@NonNull DataListener<List<DailyEvent>> listener);
}
