package com.mita.schedule.data.repository;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.mita.schedule.data.db.converter.TimeConverters;
import com.mita.schedule.data.db.dao.DateOverrideDao;
import com.mita.schedule.data.db.entity.DateOverrideEntity;
import com.mita.schedule.data.executors.AppExecutors;
import com.mita.schedule.data.mapper.DateOverrideMapper;
import com.mita.schedule.domain.common.Cancellable;
import com.mita.schedule.domain.common.DataListener;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.repository.DateOverrideReader;
import com.mita.schedule.domain.repository.DateOverrideWriter;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class RoomDateOverrideRepository implements DateOverrideReader, DateOverrideWriter {

    private final DateOverrideDao dao;
    private final AppExecutors executors;

    public RoomDateOverrideRepository(@NonNull DateOverrideDao dao,
                                      @NonNull AppExecutors executors) {
        this.dao = Objects.requireNonNull(dao, "dao must not be null");
        this.executors = Objects.requireNonNull(executors, "executors must not be null");
    }

    @NonNull
    @Override
    public CompletableFuture<List<DateOverrideEvent>> getForDate(@NonNull LocalDate date) {
        return CompletableFuture.supplyAsync(() -> {
            LocalDate safeDate = Objects.requireNonNull(date, "date must not be null");
            return DateOverrideMapper.toDomainList(dao.getForDateNow(toIsoDate(safeDate)));
        }, executors.io());
    }

    @NonNull
    @Override
    public CompletableFuture<List<DateOverrideEvent>> getBetween(
            @NonNull LocalDate startInclusive, @NonNull LocalDate endInclusive) {
        return CompletableFuture.supplyAsync(() -> {
            LocalDate safeStart =
                    Objects.requireNonNull(startInclusive, "startInclusive must not be null");
            LocalDate safeEnd =
                    Objects.requireNonNull(endInclusive, "endInclusive must not be null");
            if (safeStart.isAfter(safeEnd)) {
                throw new IllegalArgumentException(
                        "startInclusive must not be after endInclusive");
            }
            return DateOverrideMapper.toDomainList(
                    dao.getBetweenNow(toIsoDate(safeStart), toIsoDate(safeEnd)));
        }, executors.io());
    }

    @NonNull
    @Override
    public Cancellable observeForDate(@NonNull LocalDate date,
                                      @NonNull DataListener<List<DateOverrideEvent>> listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        String isoDate = toIsoDate(Objects.requireNonNull(date, "date must not be null"));
        LiveData<List<DateOverrideEntity>> liveData = dao.observeForDate(isoDate);
        Observer<List<DateOverrideEntity>> observer =
                entities -> listener.onData(DateOverrideMapper.toDomainList(entities));
        executors.main().execute(() -> liveData.observeForever(observer));
        return () -> executors.main().execute(() -> liveData.removeObserver(observer));
    }

    @NonNull
    @Override
    public CompletableFuture<DateOverrideEvent> create(@NonNull DateOverrideEvent draft) {
        return CompletableFuture.supplyAsync(() -> {
            DateOverrideEvent safeDraft =
                    Objects.requireNonNull(draft, "draft must not be null");
            long id = dao.insert(DateOverrideMapper.toEntity(safeDraft));
            return safeDraft.withId(id);
        }, executors.io());
    }

    @NonNull
    @Override
    public CompletableFuture<Void> update(@NonNull DateOverrideEvent event) {
        return CompletableFuture.runAsync(() -> {
            DateOverrideEvent safeEvent =
                    Objects.requireNonNull(event, "event must not be null");
            if (safeEvent.getId() <= 0L) {
                throw new IllegalArgumentException("event must be persisted before update");
            }
            dao.update(DateOverrideMapper.toEntity(safeEvent));
        }, executors.io());
    }

    @NonNull
    @Override
    public CompletableFuture<Void> delete(long id) {
        return CompletableFuture.runAsync(() -> dao.deleteById(id), executors.io());
    }

    @NonNull
    private static String toIsoDate(@NonNull LocalDate date) {
        return Objects.requireNonNull(
                TimeConverters.fromLocalDate(date), "isoDate must not be null");
    }
}
