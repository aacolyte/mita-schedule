package com.mita.schedule.data.notification;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.Reminder;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Stable identity helpers for reminders: the alarm {@link Intent} data URI,
 * the {@link PendingIntent} flags, the extra keys shared between
 * {@link AlarmManagerScheduler} and {@link AlarmReceiver}, and the 31-bit
 * notification id derived from a reminder id.
 */
public final class ReminderIds {

    public static final int REQUEST_CODE = 0;

    public static final String EXTRA_REMINDER_ID = "com.mita.schedule.extra.REMINDER_ID";
    public static final String EXTRA_TITLE = "com.mita.schedule.extra.TITLE";
    public static final String EXTRA_DATE_ISO = "com.mita.schedule.extra.DATE_ISO";
    public static final String EXTRA_START_SECOND = "com.mita.schedule.extra.START_SECOND";
    public static final String EXTRA_END_SECOND = "com.mita.schedule.extra.END_SECOND";

    private static final String SCHEME_PREFIX = "mita://reminder/";

    private ReminderIds() {
    }

    /**
     * 31-bit FNV-1a hash of the reminder id. Collisions only replace an
     * already-posted notification, which is acceptable per the design.
     */
    public static int notificationId(@NonNull String reminderId) {
        Objects.requireNonNull(reminderId, "reminderId must not be null");
        int hash = 0x811c9dc5;
        for (byte value : reminderId.getBytes(StandardCharsets.UTF_8)) {
            hash ^= value & 0xff;
            hash *= 0x01000193;
        }
        return hash & 0x7fffffff;
    }

    @NonNull
    public static Uri alarmDataUri(@NonNull String reminderId) {
        Objects.requireNonNull(reminderId, "reminderId must not be null");
        return Uri.parse(SCHEME_PREFIX + Uri.encode(reminderId));
    }

    /**
     * Base alarm intent carrying only the component and the data URI. Because
     * extras do not participate in {@link Intent} equality, an intent built
     * here matches the one built by {@link #buildAlarmIntent} for cancel
     * purposes.
     */
    @NonNull
    public static Intent baseAlarmIntent(@NonNull Context context,
                                         @NonNull String reminderId) {
        Objects.requireNonNull(context, "context must not be null");
        return new Intent(context, AlarmReceiver.class)
                .setData(alarmDataUri(reminderId));
    }

    @NonNull
    public static Intent buildAlarmIntent(@NonNull Context context,
                                          @NonNull Reminder reminder) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(reminder, "reminder must not be null");
        return baseAlarmIntent(context, reminder.getReminderId())
                .putExtra(EXTRA_REMINDER_ID, reminder.getReminderId())
                .putExtra(EXTRA_TITLE, reminder.getTitle())
                .putExtra(EXTRA_DATE_ISO, reminder.getTriggerAt().toLocalDate().toString())
                .putExtra(EXTRA_START_SECOND, reminder.getStartTime().toSecondOfDay())
                .putExtra(EXTRA_END_SECOND, reminder.getEndTime().toSecondOfDay());
    }

    @NonNull
    public static PendingIntent alarmPendingIntent(@NonNull Context context,
                                                   @NonNull Intent intent) {
        Objects.requireNonNull(context, "context must not be null");
        Objects.requireNonNull(intent, "intent must not be null");
        return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
