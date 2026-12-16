package com.mita.schedule.di;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.mita.schedule.ui.calendar.CalendarViewModel;
import com.mita.schedule.ui.daily.DailyScheduleViewModel;

import java.util.Objects;

public final class ViewModelFactory implements ViewModelProvider.Factory {

    private final AppContainer container;

    public ViewModelFactory(@NonNull AppContainer container) {
        this.container = Objects.requireNonNull(container, "container must not be null");
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(DailyScheduleViewModel.class)) {
            return (T) new DailyScheduleViewModel(
                    container.getObserveDailyEventsUseCase(),
                    container.getCreateDailyEventUseCase(),
                    container.getUpdateDailyEventUseCase(),
                    container.getDeleteDailyEventUseCase(),
                    container.getSetDailyEventEnabledUseCase(),
                    container.getClockSupplier(),
                    container.getExecutors().main());
        }
        if (modelClass.isAssignableFrom(CalendarViewModel.class)) {
            return (T) new CalendarViewModel(
                    container.getObserveEffectiveDayUseCase(),
                    container.getCreateDateOverrideUseCase(),
                    container.getUpdateDateOverrideUseCase(),
                    container.getDeleteDateOverrideUseCase(),
                    container.getClockSupplier(),
                    container.getExecutors().main());
        }
        throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
    }
}
