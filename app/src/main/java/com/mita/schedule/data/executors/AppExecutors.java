package com.mita.schedule.data.executors;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Central thread pools: Room IO work, main-thread bridging, and a serialized
 * single-thread executor for alarm refresh chaining.
 */
public final class AppExecutors {

    private static final int IO_THREAD_COUNT = 3;

    private final ExecutorService io;
    private final Executor main;
    private final ExecutorService alarm;

    public AppExecutors() {
        this(
                Executors.newFixedThreadPool(IO_THREAD_COUNT, new NamedThreadFactory("mita-io-")),
                new Handler(Looper.getMainLooper())::post,
                Executors.newSingleThreadExecutor(new NamedThreadFactory("mita-alarm-")));
    }

    public AppExecutors(@NonNull ExecutorService io,
                        @NonNull Executor main,
                        @NonNull ExecutorService alarm) {
        this.io = Objects.requireNonNull(io, "io must not be null");
        this.main = Objects.requireNonNull(main, "main must not be null");
        this.alarm = Objects.requireNonNull(alarm, "alarm must not be null");
    }

    @NonNull
    public ExecutorService io() {
        return io;
    }

    @NonNull
    public Executor main() {
        return main;
    }

    @NonNull
    public ExecutorService alarm() {
        return alarm;
    }

    private static final class NamedThreadFactory implements ThreadFactory {

        private final String prefix;
        private final AtomicInteger counter = new AtomicInteger(1);

        private NamedThreadFactory(@NonNull String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(@NonNull Runnable runnable) {
            Thread thread = new Thread(runnable, prefix + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        }
    }
}
