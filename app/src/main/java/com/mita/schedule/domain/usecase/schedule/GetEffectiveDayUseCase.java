package com.mita.schedule.domain.usecase.schedule;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;

import java.time.LocalDate;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class GetEffectiveDayUseCase {

    private final DailyEventReader dailyReader;
    private final DateOverrideReader overrideReader;
    private final EffectiveScheduleResolver resolver;

    public GetEffectiveDayUseCase(@NonNull DailyEventReader dailyReader,
                                  @NonNull DateOverrideReader overrideReader,
                                  @NonNull EffectiveScheduleResolver resolver) {
        this.dailyReader = Objects.requireNonNull(dailyReader, "dailyReader must not be null");
        this.overrideReader =
                Objects.requireNonNull(overrideReader, "overrideReader must not be null");
        this.resolver = Objects.requireNonNull(resolver, "resolver must not be null");
    }

    @NonNull
    public CompletableFuture<DaySchedule> execute(@NonNull LocalDate date) {
        final LocalDate safeDate;
        try {
            safeDate = Objects.requireNonNull(date, "date must not be null");
        } catch (RuntimeException e) {
            return failedFuture(e);
        }
        return dailyReader.getEnabled().thenCombine(
                overrideReader.getForDate(safeDate),
                (dailyEvents, overrides) -> resolver.resolve(safeDate, dailyEvents, overrides));
    }

    @NonNull
    private static <T> CompletableFuture<T> failedFuture(@NonNull Throwable throwable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(throwable);
        return future;
    }
}
