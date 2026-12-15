package com.mita.schedule.data.notification;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;

import com.mita.schedule.R;

import java.util.Objects;

/**
 * Owns the single {@code event_start} notification channel. Creation is
 * idempotent, so it is safe to call from {@code Application#onCreate} and
 * defensively before every post.
 */
public final class NotificationChannels {

    public static final String CHANNEL_ID = "event_start";

    private NotificationChannels() {
    }

    public static void create(@NonNull Context context) {
        Objects.requireNonNull(context, "context must not be null");
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager =
                context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription(context.getString(R.string.notification_channel_description));
        manager.createNotificationChannel(channel);
    }
}
