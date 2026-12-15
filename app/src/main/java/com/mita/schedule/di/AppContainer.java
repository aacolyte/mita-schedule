package com.mita.schedule.di;

import android.content.Context;

import androidx.annotation.NonNull;

import com.mita.schedule.data.db.AppDatabase;
import com.mita.schedule.data.executors.AppExecutors;
import com.mita.schedule.data.notification.AlarmManagerScheduler;
import com.mita.schedule.data.notification.NotificationPublisher;
import com.mita.schedule.data.notification.ScheduleRefresherImpl;
import com.mita.schedule.data.notification.ScheduledAlarmRegistryImpl;
import com.mita.schedule.data.repository.RoomDailyEventRepository;
import com.mita.schedule.data.repository.RoomDateOverrideRepository;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;
import com.mita.schedule.domain.resolver.UnionSubtractPolicy;
import com.mita.schedule.domain.scheduler.AlarmScheduler;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;
import com.mita.schedule.domain.scheduler.ScheduledAlarmRegistry;
import com.mita.schedule.domain.usecase.daily.CreateDailyEventUseCase;
import com.mita.schedule.domain.usecase.daily.DeleteDailyEventUseCase;
import com.mita.schedule.domain.usecase.daily.ObserveDailyEventsUseCase;
import com.mita.schedule.domain.usecase.daily.SetDailyEventEnabledUseCase;
import com.mita.schedule.domain.usecase.daily.UpdateDailyEventUseCase;
import com.mita.schedule.domain.usecase.override.CreateDateOverrideUseCase;
import com.mita.schedule.domain.usecase.override.DeleteDateOverrideUseCase;
import com.mita.schedule.domain.usecase.notification.RescheduleNotificationsUseCase;
import com.mita.schedule.domain.usecase.override.UpdateDateOverrideUseCase;
import com.mita.schedule.domain.usecase.schedule.GetEffectiveDayUseCase;
import com.mita.schedule.domain.usecase.schedule.GetEffectiveRangeUseCase;
import com.mita.schedule.domain.usecase.schedule.ObserveEffectiveDayUseCase;

import java.time.Clock;
import java.util.Objects;
import java.util.function.Supplier;

public final class AppContainer {

    private final AppExecutors executors;
    private final DailyEventReader dailyEventReader;
    private final DateOverrideReader dateOverrideReader;
    private final EffectiveScheduleResolver effectiveScheduleResolver;
    private final Supplier<Clock> clockSupplier;
    private final AlarmScheduler alarmScheduler;
    private final ScheduledAlarmRegistry scheduledAlarmRegistry;
    private final NotificationPublisher notificationPublisher;
    private final RescheduleNotificationsUseCase rescheduleNotificationsUseCase;
    private final ScheduleRefresher scheduleRefresher;
    private final CreateDailyEventUseCase createDailyEventUseCase;
    private final UpdateDailyEventUseCase updateDailyEventUseCase;
    private final DeleteDailyEventUseCase deleteDailyEventUseCase;
    private final SetDailyEventEnabledUseCase setDailyEventEnabledUseCase;
    private final ObserveDailyEventsUseCase observeDailyEventsUseCase;
    private final CreateDateOverrideUseCase createDateOverrideUseCase;
    private final UpdateDateOverrideUseCase updateDateOverrideUseCase;
    private final DeleteDateOverrideUseCase deleteDateOverrideUseCase;
    private final GetEffectiveDayUseCase effectiveDayUseCase;
    private final GetEffectiveRangeUseCase effectiveRangeUseCase;
    private final ObserveEffectiveDayUseCase observeEffectiveDayUseCase;
    private final ViewModelFactory viewModelFactory;

    public AppContainer(@NonNull Context context) {
        Context appContext = Objects.requireNonNull(context, "context must not be null")
                .getApplicationContext();
        executors = new AppExecutors();
        AppDatabase database = AppDatabase.getInstance(appContext);
        RoomDailyEventRepository dailyRepository =
                new RoomDailyEventRepository(database.dailyEventDao(), executors);
        RoomDateOverrideRepository overrideRepository =
                new RoomDateOverrideRepository(database.dateOverrideDao(), executors);
        dailyEventReader = dailyRepository;
        dateOverrideReader = overrideRepository;
        effectiveScheduleResolver =
                new EffectiveScheduleResolver(new UnionSubtractPolicy());
        clockSupplier = Clock::systemDefaultZone;
        alarmScheduler = new AlarmManagerScheduler(appContext, clockSupplier);
        scheduledAlarmRegistry = new ScheduledAlarmRegistryImpl(appContext);
        notificationPublisher = new NotificationPublisher(appContext);
        rescheduleNotificationsUseCase = new RescheduleNotificationsUseCase(
                dailyRepository, overrideRepository, effectiveScheduleResolver,
                alarmScheduler, scheduledAlarmRegistry, clockSupplier);
        scheduleRefresher = new ScheduleRefresherImpl(rescheduleNotificationsUseCase, executors);

        // Mutating use cases call scheduleRefresher.refreshAsync() on success
        // (already part of their contracts); injecting the real refresher here
        // completes the automatic rescheduling wiring. Construction order
        // avoids cycles: ScheduleRefresherImpl depends directly only on
        // RescheduleNotificationsUseCase and AppExecutors; the scheduler and
        // registry are transitive via that use case.
        createDailyEventUseCase =
                new CreateDailyEventUseCase(dailyRepository, scheduleRefresher);
        updateDailyEventUseCase =
                new UpdateDailyEventUseCase(dailyRepository, scheduleRefresher);
        deleteDailyEventUseCase =
                new DeleteDailyEventUseCase(dailyRepository, scheduleRefresher);
        setDailyEventEnabledUseCase =
                new SetDailyEventEnabledUseCase(dailyRepository, scheduleRefresher);
        observeDailyEventsUseCase = new ObserveDailyEventsUseCase(dailyRepository);
        createDateOverrideUseCase =
                new CreateDateOverrideUseCase(overrideRepository, scheduleRefresher);
        updateDateOverrideUseCase =
                new UpdateDateOverrideUseCase(overrideRepository, scheduleRefresher);
        deleteDateOverrideUseCase =
                new DeleteDateOverrideUseCase(overrideRepository, scheduleRefresher);
        effectiveDayUseCase = new GetEffectiveDayUseCase(
                dailyRepository, overrideRepository, effectiveScheduleResolver);
        effectiveRangeUseCase = new GetEffectiveRangeUseCase(
                dailyRepository, overrideRepository, effectiveScheduleResolver);
        observeEffectiveDayUseCase = new ObserveEffectiveDayUseCase(
                dailyRepository, overrideRepository, effectiveScheduleResolver);
        viewModelFactory = new ViewModelFactory(this);
    }

    @NonNull
    public AppExecutors getExecutors() {
        return executors;
    }

    @NonNull
    public DailyEventReader getDailyEventReader() {
        return dailyEventReader;
    }

    @NonNull
    public DateOverrideReader getDateOverrideReader() {
        return dateOverrideReader;
    }

    @NonNull
    public EffectiveScheduleResolver getEffectiveScheduleResolver() {
        return effectiveScheduleResolver;
    }

    @NonNull
    public Supplier<Clock> getClockSupplier() {
        return clockSupplier;
    }

    @NonNull
    public ScheduleRefresher getScheduleRefresher() {
        return scheduleRefresher;
    }

    @NonNull
    public AlarmScheduler getAlarmScheduler() {
        return alarmScheduler;
    }

    @NonNull
    public ScheduledAlarmRegistry getScheduledAlarmRegistry() {
        return scheduledAlarmRegistry;
    }

    @NonNull
    public NotificationPublisher getNotificationPublisher() {
        return notificationPublisher;
    }

    @NonNull
    public RescheduleNotificationsUseCase getRescheduleNotificationsUseCase() {
        return rescheduleNotificationsUseCase;
    }

    @NonNull
    public CreateDailyEventUseCase getCreateDailyEventUseCase() {
        return createDailyEventUseCase;
    }

    @NonNull
    public UpdateDailyEventUseCase getUpdateDailyEventUseCase() {
        return updateDailyEventUseCase;
    }

    @NonNull
    public DeleteDailyEventUseCase getDeleteDailyEventUseCase() {
        return deleteDailyEventUseCase;
    }

    @NonNull
    public SetDailyEventEnabledUseCase getSetDailyEventEnabledUseCase() {
        return setDailyEventEnabledUseCase;
    }

    @NonNull
    public ObserveDailyEventsUseCase getObserveDailyEventsUseCase() {
        return observeDailyEventsUseCase;
    }

    @NonNull
    public CreateDateOverrideUseCase getCreateDateOverrideUseCase() {
        return createDateOverrideUseCase;
    }

    @NonNull
    public UpdateDateOverrideUseCase getUpdateDateOverrideUseCase() {
        return updateDateOverrideUseCase;
    }

    @NonNull
    public DeleteDateOverrideUseCase getDeleteDateOverrideUseCase() {
        return deleteDateOverrideUseCase;
    }

    @NonNull
    public GetEffectiveDayUseCase getEffectiveDayUseCase() {
        return effectiveDayUseCase;
    }

    @NonNull
    public GetEffectiveRangeUseCase getEffectiveRangeUseCase() {
        return effectiveRangeUseCase;
    }

    @NonNull
    public ObserveEffectiveDayUseCase getObserveEffectiveDayUseCase() {
        return observeEffectiveDayUseCase;
    }

    @NonNull
    public ViewModelFactory getViewModelFactory() {
        return viewModelFactory;
    }
}
