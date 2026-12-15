package com.mita.schedule.domain.scheduler;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.Reminder;

import java.util.Collection;

public interface AlarmScheduler {

    void schedule(@NonNull Reminder reminder);

    void cancel(@NonNull String reminderId);

    void cancelAll(@NonNull Collection<String> reminderIds);

    boolean canScheduleExactAlarms();
}
