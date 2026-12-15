package com.mita.schedule.data.notification;

import android.Manifest;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.mita.schedule.MainActivity;
import com.mita.schedule.R;
import com.mita.schedule.domain.model.Reminder;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Objects;

/**
 * Builds and posts the event-start notification for a {@link Reminder}.
 *
 * <p>Posting is permission-guarded: when {@code POST_NOTIFICATIONS} is denied
 * (API 33+) or notifications are disabled, the post is silently skipped. The
 * alarm has already fired by this point, so a denied permission never throws
 * and never blocks scheduling.</p>
 */
public final class NotificationPublisher {

    private static final String TAG = "NotificationPublisher";

    private final Context context;

    public NotificationPublisher(@NonNull Context context) {
        this.context = Objects.requireNonNull(context, "context must not be null")
                .getApplicationContext();
    }

    public void publish(@NonNull Reminder reminder) {
        Objects.requireNonNull(reminder, "reminder must not be null");
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        if (!manager.areNotificationsEnabled() || !hasPostNotificationsPermission()) {
            return;
        }
        NotificationChannels.create(context);
        try {
            manager.notify(
                    ReminderIds.notificationId(reminder.getReminderId()),
                    buildNotification(reminder));
        } catch (SecurityException exception) {
            // Permission revoked between the check above and the post: skip.
            Log.w(TAG, "Notification post skipped, permission denied", exception);
        }
    }

    private boolean hasPostNotificationsPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    @NonNull
    private Notification buildNotification(@NonNull Reminder reminder) {
        return new NotificationCompat.Builder(context, NotificationChannels.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(reminder.getTitle())
                .setContentText(formatRange(reminder.getStartTime(), reminder.getEndTime()))
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setWhen(reminder.getTriggerAt()
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli())
                .setContentIntent(contentPendingIntent())
                .build();
    }

    @NonNull
    private String formatRange(@NonNull LocalTime start, @NonNull LocalTime end) {
        DateTimeFormatter formatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                .withLocale(Locale.getDefault());
        return formatter.format(start)
                + " " + context.getString(R.string.time_range_separator) + " "
                + formatter.format(end);
    }

    @NonNull
    private PendingIntent contentPendingIntent() {
        Intent intent = new Intent(context, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(
                context,
                ReminderIds.REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
