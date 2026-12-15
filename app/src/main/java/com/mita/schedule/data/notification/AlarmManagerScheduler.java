package com.mita.schedule.data.notification;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.Reminder;
import com.mita.schedule.domain.scheduler.AlarmScheduler;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * {@link AlarmScheduler} backed by {@link AlarmManager}.
 *
 * <p>Uses {@code setExactAndAllowWhileIdle} when exact alarms are permitted and
 * falls back to a 10-minute inexact window ({@code setWindow}, which needs no
 * special permission) otherwise. A {@link SecurityException} from the exact
 * call — permission revoked between the check and the call — also falls back
 * to the inexact window. {@code setAlarmClock} is deliberately not used.</p>
 *
 * <p>PendingIntent identity is a constant request code plus a unique data URI
 * per reminder id (see {@link ReminderIds}), so re-scheduling a reminder
 * replaces its previous alarm and cancelling needs only the reminder id.</p>
 */
public final class AlarmManagerScheduler implements AlarmScheduler {

    private static final long INEXACT_WINDOW_MS = 10 * 60_000L;

    private final Context context;
    private final AlarmManager alarmManager;
    private final Supplier<Clock> clockSupplier;

    public AlarmManagerScheduler(@NonNull Context context,
                                 @NonNull Supplier<Clock> clockSupplier) {
        this.context = Objects.requireNonNull(context, "context must not be null")
                .getApplicationContext();
        this.alarmManager = Objects.requireNonNull(
                this.context.getSystemService(AlarmManager.class),
                "alarmManager must not be null");
        this.clockSupplier = Objects.requireNonNull(clockSupplier,
                "clockSupplier must not be null");
    }

    @Override
    public void schedule(@NonNull Reminder reminder) {
        Objects.requireNonNull(reminder, "reminder must not be null");
        Clock clock = Objects.requireNonNull(clockSupplier.get(),
                "clockSupplier returned null");
        long triggerAtMillis = ZonedDateTime.of(reminder.getTriggerAt(), clock.getZone())
                .toInstant()
                .toEpochMilli();
        Intent intent = ReminderIds.buildAlarmIntent(context, reminder);
        PendingIntent pendingIntent = ReminderIds.alarmPendingIntent(context, intent);
        if (canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
                return;
            } catch (SecurityException exception) {
                // Exact access revoked between check and call: fall through
                // to the inexact window below.
            }
        }
        alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP, triggerAtMillis, INEXACT_WINDOW_MS, pendingIntent);
    }

    @Override
    public void cancel(@NonNull String reminderId) {
        Objects.requireNonNull(reminderId, "reminderId must not be null");
        PendingIntent pendingIntent = ReminderIds.alarmPendingIntent(
                context, ReminderIds.baseAlarmIntent(context, reminderId));
        alarmManager.cancel(pendingIntent);
        pendingIntent.cancel();
    }

    @Override
    public void cancelAll(@NonNull Collection<String> reminderIds) {
        Objects.requireNonNull(reminderIds, "reminderIds must not be null");
        for (String reminderId : reminderIds) {
            if (reminderId != null) {
                cancel(reminderId);
            }
        }
    }

    @Override
    public boolean canScheduleExactAlarms() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true;
        }
        return alarmManager.canScheduleExactAlarms();
    }
}
