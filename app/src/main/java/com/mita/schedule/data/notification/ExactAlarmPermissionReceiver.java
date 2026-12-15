package com.mita.schedule.data.notification;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.Nullable;

import com.mita.schedule.di.AppContainer;

/**
 * Fired when exact-alarm permission is granted or revoked. A refresh upgrades
 * pending inexact-window alarms to exact alarms (or downgrades them back)
 * without waiting for the next trigger.
 */
public final class ExactAlarmPermissionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(@Nullable Context context, @Nullable Intent intent) {
        if (intent == null
                || !AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
                        .equals(intent.getAction())) {
            return;
        }
        AppContainer container = AlarmReceiver.containerOrNull(context);
        if (container != null) {
            container.getScheduleRefresher().refreshAsync();
        }
    }
}
