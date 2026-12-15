package com.mita.schedule.domain.repository;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DateOverrideEvent;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface DateOverrideReader {

    @NonNull
    CompletableFuture<List<DateOverrideEvent>> getForDate(@NonNull LocalDate date);

    @NonNull
    CompletableFuture<List<DateOverrideEvent>> getBetween(@NonNull LocalDate startInclusive,
                                                          @NonNull LocalDate endInclusive);

    @NonNull
    Cancellable observeForDate(@NonNull LocalDate date,
                               @NonNull DataListener<List<DateOverrideEvent>> listener);
}
