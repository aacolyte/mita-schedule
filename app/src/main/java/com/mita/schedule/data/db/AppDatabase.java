package com.mita.schedule.data.db;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import com.mita.schedule.data.db.converter.TimeConverters;
import com.mita.schedule.data.db.dao.DailyEventDao;
import com.mita.schedule.data.db.dao.DateOverrideDao;
import com.mita.schedule.data.db.entity.DailyEventEntity;
import com.mita.schedule.data.db.entity.DateOverrideEntity;

import java.util.Objects;

@Database(
        entities = {DailyEventEntity.class, DateOverrideEntity.class},
        version = 1,
        exportSchema = true)
@TypeConverters(TimeConverters.class)
public abstract class AppDatabase extends RoomDatabase {

    public static final String DATABASE_NAME = "mita-schedule.db";

    private static volatile AppDatabase instance;

    @NonNull
    public abstract DailyEventDao dailyEventDao();

    @NonNull
    public abstract DateOverrideDao dateOverrideDao();

    @NonNull
    public static AppDatabase getInstance(@NonNull Context context) {
        Objects.requireNonNull(context, "context must not be null");
        AppDatabase local = instance;
        if (local == null) {
            synchronized (AppDatabase.class) {
                local = instance;
                if (local == null) {
                    local = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    DATABASE_NAME)
                            .build();
                    instance = local;
                }
            }
        }
        return local;
    }
}
