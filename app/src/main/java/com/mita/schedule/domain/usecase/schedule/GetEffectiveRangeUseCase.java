package com.mita.schedule.domain.usecase.schedule;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class GetEffectiveRangeUseCase {

    private final DailyEventReader dailyReader;
    private final DateOverrideReader overrideReader;
    private final EffectiveScheduleResolver resolver;

    public GetEffectiveRangeUseCase(@NonNull DailyEventReader dailyReader,
                                    @NonNull DateOverrideReader overrideReader,
                                    @NonNull EffectiveScheduleResolver resolver) {
        this.dailyReader = Objects.requireNonNull(dailyReader, "dailyReader must not be null");
        this.overrideReader =
                Objects.requireNonNull(overrideReader, "overrideReader must not be null");
        this.resolver = Objects.requireNonNull(resolver, "resolver must not be null");
    }

    @NonNull
    public CompletableFuture<Map<LocalDate, DaySchedule>> execute(
            @NonNull LocalDate fromInclusive, @NonNull LocalDate toInclusive) {
        final LocalDate from;
        final LocalDate to;
        try {
            from = Objects.requireNonNull(fromInclusive, "fromInclusive must not be null");
            to = Objects.requireNonNull(toInclusive, "toInclusive must not be null");
            if (from.isAfter(to)) {
                throw new IllegalArgumentException(
                        "fromInclusive must not be after toInclusive");
            }
        } catch (RuntimeException e) {
            return failedFuture(e);
        }
        return dailyReader.getEnabled().thenCombine(
                overrideReader.getBetween(from, to),
                (dailyEvents, overrides) -> resolveRange(from, to, dailyEvents, overrides));
    }

    @NonNull
    private Map<LocalDate, DaySchedule> resolveRange(@NonNull LocalDate from,
                                                     @NonNull LocalDate to,
                                                     @NonNull List<DailyEvent> dailyEvents,
                                                     @NonNull List<DateOverrideEvent> overrides) {
        Map<LocalDate, List<DateOverrideEvent>> overridesByDate = new HashMap<>();
        for (DateOverrideEvent override : overrides) {
            List<DateOverrideEvent> dayOverrides =
                    overridesByDate.computeIfAbsent(override.getDate(), key -> new ArrayList<>());
            dayOverrides.add(override);
        }
        Map<LocalDate, DaySchedule> schedules = new LinkedHashMap<>();
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            List<DateOverrideEvent> dayOverrides =
                    overridesByDate.getOrDefault(date, Collections.emptyList());
            schedules.put(date, resolver.resolve(date, dailyEvents, dayOverrides));
        }
        return Collections.unmodifiableMap(schedules);
    }

    @NonNull
    private static <T> CompletableFuture<T> failedFuture(@NonNull Throwable throwable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(throwable);
        return future;
    }
}
