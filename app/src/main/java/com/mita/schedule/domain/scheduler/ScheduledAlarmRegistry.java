package com.mita.schedule.domain.scheduler;

import androidx.annotation.NonNull;

import java.util.Set;

public interface ScheduledAlarmRegistry {

    @NonNull
    Set<String> getScheduledReminderIds();

    void save(@NonNull Set<String> reminderIds);

    void clear();
}
