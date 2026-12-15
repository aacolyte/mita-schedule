package com.mita.schedule.data.db.dao;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.mita.schedule.data.db.entity.DailyEventEntity;

import java.util.List;

@Dao
public interface DailyEventDao {

    @NonNull
    @Query("SELECT * FROM daily_events ORDER BY start_time ASC, end_time ASC, id ASC")
    LiveData<List<DailyEventEntity>> observeAll();

    @NonNull
    @Query("SELECT * FROM daily_events WHERE enabled = 1 ORDER BY start_time ASC, end_time ASC, id ASC")
    List<DailyEventEntity> getEnabledNow();

    @NonNull
    @Query("SELECT * FROM daily_events ORDER BY start_time ASC, end_time ASC, id ASC")
    List<DailyEventEntity> getAllNow();

    @Insert
    long insert(@NonNull DailyEventEntity entity);

    @Update
    void update(@NonNull DailyEventEntity entity);

    @Query("UPDATE daily_events SET enabled = :enabled WHERE id = :id")
    void setEnabled(long id, boolean enabled);

    @Query("DELETE FROM daily_events WHERE id = :id")
    void deleteById(long id);
}
