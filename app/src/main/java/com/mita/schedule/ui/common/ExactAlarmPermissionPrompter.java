package com.mita.schedule.ui.common;

import android.app.AlarmManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;

import androidx.annotation.NonNull;

import com.google.android.material.snackbar.Snackbar;
import com.mita.schedule.R;

import java.util.Objects;

public final class ExactAlarmPermissionPrompter {

    private ExactAlarmPermissionPrompter() {
    }

    public static boolean canScheduleExactAlarms(@NonNull Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return true;
        }
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return alarmManager != null && alarmManager.canScheduleExactAlarms();
    }

    public static void promptIfNeeded(@NonNull View view) {
        Objects.requireNonNull(view, "view must not be null");
        Context context = view.getContext();
        if (canScheduleExactAlarms(context)) {
            return;
        }
        Snackbar.make(view, R.string.exact_alarm_permission_required, Snackbar.LENGTH_INDEFINITE)
                .setAction(R.string.action_settings, v -> openExactAlarmSettings(context))
                .show();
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
