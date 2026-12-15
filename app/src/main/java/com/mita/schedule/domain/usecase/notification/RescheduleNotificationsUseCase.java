package com.mita.schedule.domain.usecase.notification;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.model.EffectiveEvent;
import com.mita.schedule.domain.model.Reminder;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.resolver.EffectiveScheduleResolver;
import com.mita.schedule.domain.scheduler.AlarmScheduler;
import com.mita.schedule.domain.scheduler.ScheduledAlarmRegistry;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

public final class RescheduleNotificationsUseCase {

    public static final int DAILY_HORIZON_DAYS = 30;
    public static final int OVERRIDE_HORIZON_DAYS = 365;

    private final DailyEventReader dailyReader;
    private final DateOverrideReader overrideReader;
    private final EffectiveScheduleResolver resolver;
    private final AlarmScheduler scheduler;
    private final ScheduledAlarmRegistry registry;
    private final Supplier<Clock> clockSupplier;

    public RescheduleNotificationsUseCase(@NonNull DailyEventReader dailyReader,
                                          @NonNull DateOverrideReader overrideReader,
                                          @NonNull EffectiveScheduleResolver resolver,
                                          @NonNull AlarmScheduler scheduler,
                                          @NonNull ScheduledAlarmRegistry registry,
                                          @NonNull Supplier<Clock> clockSupplier) {
        this.dailyReader = Objects.requireNonNull(dailyReader, "dailyReader must not be null");
        this.overrideReader =
                Objects.requireNonNull(overrideReader, "overrideReader must not be null");
        this.resolver = Objects.requireNonNull(resolver, "resolver must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.registry = Objects.requireNonNull(registry, "registry must not be null");
        this.clockSupplier =
                Objects.requireNonNull(clockSupplier, "clockSupplier must not be null");
    }

    @NonNull
    public CompletableFuture<Void> execute() {
        final ZonedDateTime now;
        try {
            Clock clock = Objects.requireNonNull(clockSupplier.get(),
                    "clockSupplier returned null");
            now = ZonedDateTime.now(clock);
        } catch (RuntimeException e) {
            return failedFuture(e);
        }
        LocalDate today = now.toLocalDate();
        LocalDate dailyHorizonEnd = today.plusDays(DAILY_HORIZON_DAYS);
        LocalDate overrideHorizonEnd = today.plusDays(OVERRIDE_HORIZON_DAYS);
        return dailyReader.getEnabled().thenCombine(
                overrideReader.getBetween(today, overrideHorizonEnd),
                (dailyEvents, overrides) -> {
                    reschedule(now, today, dailyHorizonEnd, overrideHorizonEnd,
                            dailyEvents, overrides);
                    return null;
                });
    }

    private void reschedule(@NonNull ZonedDateTime now,
                            @NonNull LocalDate today,
                            @NonNull LocalDate dailyHorizonEnd,
                            @NonNull LocalDate overrideHorizonEnd,
                            @NonNull List<DailyEvent> dailyEvents,
                            @NonNull List<DateOverrideEvent> overrides) {
        scheduler.cancelAll(registry.getScheduledReminderIds());
        registry.clear();

        Map<LocalDate, List<DateOverrideEvent>> overridesByDate = groupByDate(overrides);
        Set<String> scheduledReminderIds = new HashSet<>();
        try {
            for (LocalDate date = today; !date.isAfter(dailyHorizonEnd);
                    date = date.plusDays(1)) {
                List<DateOverrideEvent> dayOverrides =
                        overridesByDate.getOrDefault(date, Collections.emptyList());
                scheduleDay(resolver.resolve(date, dailyEvents, dayOverrides),
                        now, scheduledReminderIds);
            }
            for (LocalDate date = dailyHorizonEnd.plusDays(1); !date.isAfter(overrideHorizonEnd);
                    date = date.plusDays(1)) {
                List<DateOverrideEvent> dayOverrides = overridesByDate.get(date);
                if (dayOverrides != null) {
                    scheduleDay(resolver.resolve(date, Collections.emptyList(), dayOverrides),
                            now, scheduledReminderIds);
                }
            }
        } finally {
            registry.save(new HashSet<>(scheduledReminderIds));
        }
    }

    private void scheduleDay(@NonNull DaySchedule day,
                             @NonNull ZonedDateTime now,
                             @NonNull Set<String> scheduledReminderIds) {
        for (EffectiveEvent event : day.getEvents()) {
            ZonedDateTime triggerAt = ZonedDateTime.of(event.startDateTime(), now.getZone());
            if (!triggerAt.toInstant().isAfter(now.toInstant())) {
                continue;
            }
            Reminder reminder = Reminder.from(event);
            scheduler.schedule(reminder);
            scheduledReminderIds.add(reminder.getReminderId());
        }
    }

    @NonNull
    private static Map<LocalDate, List<DateOverrideEvent>> groupByDate(
            @NonNull List<DateOverrideEvent> overrides) {
        Map<LocalDate, List<DateOverrideEvent>> grouped = new HashMap<>();
        for (DateOverrideEvent override : overrides) {
            List<DateOverrideEvent> dayOverrides =
                    grouped.computeIfAbsent(override.getDate(), key -> new ArrayList<>());
            dayOverrides.add(override);
        }
        return grouped;
    }

    @NonNull
    private static <T> CompletableFuture<T> failedFuture(@NonNull Throwable throwable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(throwable);
        return future;
    }
}
