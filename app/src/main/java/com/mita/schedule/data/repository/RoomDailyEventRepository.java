package com.mita.schedule.data.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.mita.schedule.data.db.dao.DailyEventDao;
import com.mita.schedule.data.db.entity.DailyEventEntity;
import com.mita.schedule.data.executors.AppExecutors;
import com.mita.schedule.data.mapper.DailyEventMapper;
import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.repository.DailyEventReader;
import com.mita.schedule.domain.repository.DailyEventWriter;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class RoomDailyEventRepository implements DailyEventReader, DailyEventWriter {

    private final DailyEventDao dao;
    private final AppExecutors executors;

    public RoomDailyEventRepository(@NonNull DailyEventDao dao, @NonNull AppExecutors executors) {
        this.dao = Objects.requireNonNull(dao, "dao must not be null");
        this.executors = Objects.requireNonNull(executors, "executors must not be null");
    }

    @NonNull
    @Override
    public CompletableFuture<List<DailyEvent>> getAll() {
        return CompletableFuture.supplyAsync(
                () -> DailyEventMapper.toDomainList(dao.getAllNow()),
                executors.io());
    }

    @NonNull
    @Override
    public CompletableFuture<List<DailyEvent>> getEnabled() {
        return CompletableFuture.supplyAsync(
                () -> DailyEventMapper.toDomainList(dao.getEnabledNow()),
                executors.io());
    }

    @NonNull
    @Override
    public Cancellable observeAll(@NonNull DataListener<List<DailyEvent>> listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        LiveData<List<DailyEventEntity>> liveData = dao.observeAll();
        Observer<List<DailyEventEntity>> observer =
                entities -> listener.onData(DailyEventMapper.toDomainList(entities));
        executors.main().execute(() -> liveData.observeForever(observer));
        return () -> executors.main().execute(() -> liveData.removeObserver(observer));
    }

    @NonNull
    @Override
    public CompletableFuture<DailyEvent> create(@NonNull DailyEvent draft) {
        return CompletableFuture.supplyAsync(() -> {
            DailyEvent safeDraft = Objects.requireNonNull(draft, "draft must not be null");
            long id = dao.insert(DailyEventMapper.toEntity(safeDraft));
            return safeDraft.withId(id);
        }, executors.io());
    }

    @NonNull
    @Override
    public CompletableFuture<Void> update(@NonNull DailyEvent event) {
        return CompletableFuture.runAsync(() -> {
            DailyEvent safeEvent = Objects.requireNonNull(event, "event must not be null");
            if (safeEvent.getId() <= 0L) {
                throw new IllegalArgumentException("event must be persisted before update");
            }
            dao.update(DailyEventMapper.toEntity(safeEvent));
        }, executors.io());
    }

    @NonNull
    @Override
    public CompletableFuture<Void> delete(long id) {
        return CompletableFuture.runAsync(() -> dao.deleteById(id), executors.io());
    }

    @NonNull
    @Override
    public CompletableFuture<Void> setEnabled(long id, boolean enabled) {
        return CompletableFuture.runAsync(() -> dao.setEnabled(id, enabled), executors.io());
    }
}
