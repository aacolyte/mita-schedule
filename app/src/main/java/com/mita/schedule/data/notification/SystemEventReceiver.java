package com.mita.schedule.data.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.mita.schedule.di.AppContainer;

/**
 * Restores or recomputes alarms after system events that clear or invalidate
 * them: device reboot ({@code BOOT_COMPLETED}), manual clock change
 * ({@code TIME_SET}), timezone change ({@code TIMEZONE_CHANGED}), and app
 * update ({@code MY_PACKAGE_REPLACED}). Every trigger funnels into the
 * serialized {@code ScheduleRefresher}, which re-reads the clock supplier so
 * a new timezone is picked up immediately.
 */
public final class SystemEventReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(@Nullable Context context, @Nullable Intent intent) {
        if (intent == null || !isHandled(intent.getAction())) {
            return;
        }
        AppContainer container = AlarmReceiver.containerOrNull(context);
        if (container != null) {
            container.getScheduleRefresher().refreshAsync();
        }
    }

    private static boolean isHandled(@Nullable String action) {
        return Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
    }
}
