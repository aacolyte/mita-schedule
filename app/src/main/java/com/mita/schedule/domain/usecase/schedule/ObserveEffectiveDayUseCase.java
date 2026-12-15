package com.mita.schedule.domain.usecase.schedule;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public final class ObserveEffectiveDayUseCase {

    private final DailyEventReader dailyReader;
    private final DateOverrideReader overrideReader;
    private final EffectiveScheduleResolver resolver;

    public ObserveEffectiveDayUseCase(@NonNull DailyEventReader dailyReader,
                                      @NonNull DateOverrideReader overrideReader,
                                      @NonNull EffectiveScheduleResolver resolver) {
        this.dailyReader = Objects.requireNonNull(dailyReader, "dailyReader must not be null");
        this.overrideReader =
                Objects.requireNonNull(overrideReader, "overrideReader must not be null");
        this.resolver = Objects.requireNonNull(resolver, "resolver must not be null");
    }

    @NonNull
    public Cancellable execute(@NonNull LocalDate date,
                               @NonNull DataListener<DaySchedule> listener) {
        LocalDate safeDate = Objects.requireNonNull(date, "date must not be null");
        DataListener<DaySchedule> safeListener =
                Objects.requireNonNull(listener, "listener must not be null");
        EmissionState state = new EmissionState(safeDate, safeListener);
        Cancellable dailyCancellable = dailyReader.observeAll(state::onDailyEvents);
        Cancellable overrideCancellable =
                overrideReader.observeForDate(safeDate, state::onOverrides);
        return () -> {
            state.cancel();
            dailyCancellable.cancel();
            overrideCancellable.cancel();
        };
    }

    private final class EmissionState {

        private final LocalDate date;
        private final DataListener<DaySchedule> listener;
        private List<DailyEvent> dailyEvents;
        private List<DateOverrideEvent> overrides;
        private boolean cancelled;

        private EmissionState(@NonNull LocalDate date,
                              @NonNull DataListener<DaySchedule> listener) {
            this.date = date;
            this.listener = listener;
        }

        private synchronized void onDailyEvents(@NonNull List<DailyEvent> events) {
            if (cancelled) {
                return;
            }
            dailyEvents = events;
            emitIfReady();
        }

        private synchronized void onOverrides(@NonNull List<DateOverrideEvent> events) {
            if (cancelled) {
                return;
            }
            overrides = events;
            emitIfReady();
        }

        private void emitIfReady() {
            if (dailyEvents == null || overrides == null) {
                return;
            }
            DaySchedule schedule = resolver.resolve(date, dailyEvents, overrides);
            listener.onData(schedule);
        }

        private synchronized void cancel() {
            cancelled = true;
        }
    }
}
