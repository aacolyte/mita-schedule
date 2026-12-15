package com.mita.schedule.domain.usecase.daily;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.repository.DailyEventReader;

import java.util.List;
import java.util.Objects;

public final class ObserveDailyEventsUseCase {

    private final DailyEventReader reader;

    public ObserveDailyEventsUseCase(@NonNull DailyEventReader reader) {
        this.reader = Objects.requireNonNull(reader, "reader must not be null");
    }

    @NonNull
    public Cancellable execute(@NonNull DataListener<List<DailyEvent>> listener) {
        return reader.observeAll(Objects.requireNonNull(listener, "listener must not be null"));
    }
}
