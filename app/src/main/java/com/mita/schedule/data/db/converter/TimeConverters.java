package com.mita.schedule.data.db.converter;

import androidx.annotation.Nullable;
import androidx.room.TypeConverter;

import java.time.LocalDate;
import java.time.LocalTime;

public final class TimeConverters {

    private TimeConverters() {
    }

    @TypeConverter
    @Nullable
    public static Integer fromLocalTime(@Nullable LocalTime time) {
        return time == null ? null : time.toSecondOfDay();
    }

    @TypeConverter
    @Nullable
    public static LocalTime toLocalTime(@Nullable Integer secondOfDay) {
        return secondOfDay == null ? null : LocalTime.ofSecondOfDay(secondOfDay);
    }

    @TypeConverter
    @Nullable
    public static String fromLocalDate(@Nullable LocalDate date) {
        return date == null ? null : date.toString();
    }

    @TypeConverter
    @Nullable
    public static LocalDate toLocalDate(@Nullable String isoDate) {
        return isoDate == null ? null : LocalDate.parse(isoDate);
    }
}
