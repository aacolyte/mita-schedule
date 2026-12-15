package com.mita.schedule.data.db.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import java.time.LocalTime;

@Entity(tableName = "daily_events")
public class DailyEventEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String title;

    @NonNull
    @ColumnInfo(name = "start_time")
    public LocalTime startTime;

    @NonNull
    @ColumnInfo(name = "end_time")
    public LocalTime endTime;

    public boolean enabled;
}
