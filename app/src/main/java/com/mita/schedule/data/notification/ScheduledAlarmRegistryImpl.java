package com.mita.schedule.data.notification;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.scheduler.ScheduledAlarmRegistry;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * {@link ScheduledAlarmRegistry} backed by {@link SharedPreferences}, so the
 * set of scheduled reminder ids survives process death and is available after
 * a reboot for cancel-before-schedule. Writes use {@code commit()} on the
 * caller's (non-main) thread so the set is durable before scheduling proceeds.
 */
public final class ScheduledAlarmRegistryImpl implements ScheduledAlarmRegistry {

    private static final String TAG = "ScheduledAlarms";
    private static final String PREFS_NAME = "scheduled_alarm_registry";
    private static final String KEY_SCHEDULED_REMINDER_IDS = "scheduled_reminder_ids";

    /** Practical AlarmManager alarm cap; exceeding it only logs a warning. */
    private static final int EXPECTED_ALARM_LIMIT = 500;

    private final SharedPreferences preferences;
    private final Object lock = new Object();

    public ScheduledAlarmRegistryImpl(@NonNull Context context) {
        Context appContext = Objects.requireNonNull(context, "context must not be null")
                .getApplicationContext();
        this.preferences = Objects.requireNonNull(
                appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                "preferences must not be null");
    }

    @NonNull
    @Override
    public Set<String> getScheduledReminderIds() {
        synchronized (lock) {
            return new HashSet<>(
                    preferences.getStringSet(KEY_SCHEDULED_REMINDER_IDS, Collections.emptySet()));
        }
    }

    @Override
    public void save(@NonNull Set<String> reminderIds) {
        Objects.requireNonNull(reminderIds, "reminderIds must not be null");
        synchronized (lock) {
            Set<String> copy = new HashSet<>(reminderIds);
            copy.remove(null);
            if (copy.size() > EXPECTED_ALARM_LIMIT) {
                Log.w(TAG, "Scheduled alarm count " + copy.size()
                        + " exceeds expected limit of " + EXPECTED_ALARM_LIMIT);
            }
            boolean saved = preferences.edit()
                    .putStringSet(KEY_SCHEDULED_REMINDER_IDS, copy).commit();
            if (!saved) {
                Log.w(TAG, "Failed to persist scheduled reminder ids");
            }
        }
    }

    @Override
    public void clear() {
        synchronized (lock) {
            boolean cleared = preferences.edit().remove(KEY_SCHEDULED_REMINDER_IDS).commit();
            if (!cleared) {
                Log.w(TAG, "Failed to clear scheduled reminder ids");
            }
        }
    }
}
