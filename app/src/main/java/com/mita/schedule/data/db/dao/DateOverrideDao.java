package com.mita.schedule.data.db.dao;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.mita.schedule.data.db.entity.DateOverrideEntity;

import java.util.List;

@Dao
public interface DateOverrideDao {

    @NonNull
    @Query("SELECT * FROM date_overrides WHERE date = :isoDate ORDER BY start_time ASC, end_time ASC, id ASC")
    LiveData<List<DateOverrideEntity>> observeForDate(@NonNull String isoDate);

    @NonNull
    @Query("SELECT * FROM date_overrides WHERE date = :isoDate ORDER BY start_time ASC, end_time ASC, id ASC")
    List<DateOverrideEntity> getForDateNow(@NonNull String isoDate);

    @NonNull
    @Query("SELECT * FROM date_overrides WHERE date BETWEEN :startIso AND :endIso ORDER BY date ASC, start_time ASC, end_time ASC, id ASC")
    List<DateOverrideEntity> getBetweenNow(@NonNull String startIso, @NonNull String endIso);

    @Insert
    long insert(@NonNull DateOverrideEntity entity);

    @Update
    void update(@NonNull DateOverrideEntity entity);

    @Query("DELETE FROM date_overrides WHERE id = :id")
    void deleteById(long id);
}
