package com.mita.schedule.data.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mita.schedule.MitaScheduleApplication;
import com.mita.schedule.di.AppContainer;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.model.EffectiveEvent;
import com.mita.schedule.domain.model.Reminder;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.concurrent.CompletableFuture;

/**
 * Fired by {@link AlarmManagerScheduler} when a reminder triggers.
 *
 * <p>Re-resolves the effective schedule for the intent's date and verifies the
 * reminder id and expected start second still exist, guarding against
 * edit/delete races between scheduling and firing. A verified reminder is
 * published from its current data; a stale one is skipped. Either way a
 * refresh tops up the scheduling horizon before the async result finishes.</p>
 */
public final class AlarmReceiver extends BroadcastReceiver {

    private static final String TAG = "AlarmReceiver";

    @Override
    public void onReceive(@Nullable Context context, @Nullable Intent intent) {
        AppContainer container = containerOrNull(context);
        if (container == null || intent == null) {
            return;
        }
        String reminderId = intent.getStringExtra(ReminderIds.EXTRA_REMINDER_ID);
        LocalDate date = parseDate(intent.getStringExtra(ReminderIds.EXTRA_DATE_ISO));
        int expectedStartSecond = intent.getIntExtra(ReminderIds.EXTRA_START_SECOND, -1);
        if (reminderId == null || reminderId.isEmpty() || date == null || expectedStartSecond < 0) {
            container.getScheduleRefresher().refreshAsync();
            return;
        }

        PendingResult pendingResult = goAsync();
        final CompletableFuture<DaySchedule> verification;
        try {
            verification = container.getEffectiveDayUseCase().execute(date);
        } catch (RuntimeException exception) {
            Log.w(TAG, "Could not verify reminder " + reminderId, exception);
            finishWithRefresh(container, pendingResult);
            return;
        }
        verification.whenCompleteAsync((daySchedule, error) -> {
            try {
                if (error != null) {
                    Log.w(TAG, "Could not verify reminder " + reminderId, error);
                } else {
                    publishIfCurrent(container, reminderId, expectedStartSecond, daySchedule);
                }
            } catch (RuntimeException exception) {
                Log.w(TAG, "Could not verify reminder " + reminderId, exception);
            } finally {
                finishWithRefresh(container, pendingResult);
            }
        }, container.getExecutors().io());
    }

    private static void publishIfCurrent(@NonNull AppContainer container,
                                         @NonNull String reminderId,
                                         int expectedStartSecond,
                                         @NonNull DaySchedule daySchedule) {
        for (EffectiveEvent event : daySchedule.getEvents()) {
            Reminder current = Reminder.from(event);
            if (reminderId.equals(current.getReminderId())
                    && event.getStartTime().toSecondOfDay() == expectedStartSecond) {
                container.getNotificationPublisher().publish(current);
                return;
            }
        }
    }

    private static void finishWithRefresh(@NonNull AppContainer container,
                                          @NonNull PendingResult pendingResult) {
        try {
            container.getScheduleRefresher().refreshAsync();
        } finally {
            pendingResult.finish();
        }
    }

    @Nullable
    private static LocalDate parseDate(@Nullable String isoDate) {
        if (isoDate == null) {
            return null;
        }
        try {
            return LocalDate.parse(isoDate);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    /**
     * Shared lookup for the notification receivers in this package. Returns
     * {@code null} when the context is not the application context of
     * {@link MitaScheduleApplication} (e.g. a test harness), so receivers
     * simply no-op instead of crashing the broadcast.
     */
    @Nullable
    static AppContainer containerOrNull(@Nullable Context context) {
        if (context == null) {
            return null;
        }
        Context appContext = context.getApplicationContext();
        if (!(appContext instanceof MitaScheduleApplication)) {
            return null;
        }
        try {
            return ((MitaScheduleApplication) appContext).getContainer();
        } catch (IllegalStateException exception) {
            return null;
        }
    }
}
