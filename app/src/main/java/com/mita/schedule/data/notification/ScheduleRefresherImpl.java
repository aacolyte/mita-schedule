package com.mita.schedule.data.notification;

import android.util.Log;

import androidx.annotation.NonNull;

import com.mita.schedule.data.executors.AppExecutors;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;
import com.mita.schedule.domain.usecase.notification.RescheduleNotificationsUseCase;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * Serializes refresh executions: each new run is chained onto the previous
 * run's completion, so cancel/schedule pairs from concurrent triggers (CRUD,
 * boot, alarm firing) never interleave. A failed run is logged and swallowed
 * so it cannot block later refreshes.
 *
 * <p>{@link #refreshAsync()} returns immediately and is safe to call from the
 * main thread or a receiver thread: the run itself is initiated on the
 * single-thread alarm executor and its database work runs on the IO pool via
 * the repositories used by {@link RescheduleNotificationsUseCase}.</p>
 */
public final class ScheduleRefresherImpl implements ScheduleRefresher {

    private static final String TAG = "ScheduleRefresher";

    private final RescheduleNotificationsUseCase useCase;
    private final AppExecutors executors;
    private final Object lock = new Object();

    private CompletableFuture<Void> tail = CompletableFuture.completedFuture(null);

    public ScheduleRefresherImpl(@NonNull RescheduleNotificationsUseCase useCase,
                                 @NonNull AppExecutors executors) {
        this.useCase = Objects.requireNonNull(useCase, "useCase must not be null");
        this.executors = Objects.requireNonNull(executors, "executors must not be null");
    }

    @Override
    public void refreshAsync() {
        synchronized (lock) {
            tail = tail.handle((result, error) -> {
                        if (error != null) {
                            Log.w(TAG, "Previous notification refresh failed", error);
                        }
                        return null;
                    })
                    .thenComposeAsync(result -> useCase.execute(), executors.alarm());
        }
    }
}
