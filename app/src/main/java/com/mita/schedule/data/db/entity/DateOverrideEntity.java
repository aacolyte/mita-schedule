package com.mita.schedule.data.db.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity(tableName = "date_overrides", indices = @Index(value = "date"))
public class DateOverrideEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public LocalDate date;

    @NonNull
    public String title;

    @NonNull
    @ColumnInfo(name = "start_time")
    public LocalTime startTime;

    @NonNull
    @ColumnInfo(name = "end_time")
    public LocalTime endTime;
}
