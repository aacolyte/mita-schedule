package com.mita.schedule.ui.common;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.snackbar.Snackbar;
import com.mita.schedule.R;
import com.mita.schedule.domain.scheduler.AlarmScheduler;

import java.util.Objects;

/**
 * Exact-alarm permission feedback. The capability check goes through the
 * domain {@link AlarmScheduler} (DIP: UI code never queries AlarmManager
 * directly), while this class owns only the Snackbar presentation and the
 * Settings deep link. When exact alarms are unavailable the scheduler falls
 * back to an inexact window, so prompting is advisory and never blocks use.
 */
public final class ExactAlarmPermissionPrompter {

    private ExactAlarmPermissionPrompter() {
    }

    /**
     * Shows an indefinite Snackbar with a Settings action when exact alarms
     * cannot be scheduled, and returns it so the caller can dismiss it once
     * permission is granted (e.g. after returning from Settings). Returns
     * {@code null} when exact alarms are permitted and nothing was shown.
     * Must be called on the main thread.
     */
    @Nullable
    public static Snackbar promptIfNeeded(@NonNull View view,
                                          @NonNull AlarmScheduler alarmScheduler) {
        Objects.requireNonNull(view, "view must not be null");
        Objects.requireNonNull(alarmScheduler, "alarmScheduler must not be null");
        if (alarmScheduler.canScheduleExactAlarms()) {
            return null;
        }
        Context context = view.getContext();
        Snackbar snackbar = Snackbar.make(
                view, R.string.exact_alarm_permission_required, Snackbar.LENGTH_INDEFINITE);
        snackbar.setAction(R.string.action_settings, v -> openExactAlarmSettings(context));
        snackbar.show();
        return snackbar;
    }

    public static void openExactAlarmSettings(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:" + context.getPackageName()));
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException exception) {
            openAppDetailsSettings(context);
        }
    }

    private static void openAppDetailsSettings(@NonNull Context context) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + context.getPackageName()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
        }
    }
}
