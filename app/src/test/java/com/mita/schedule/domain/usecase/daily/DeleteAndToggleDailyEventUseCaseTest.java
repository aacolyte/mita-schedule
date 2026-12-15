package com.mita.schedule.domain.usecase.daily;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.repository.DailyEventWriter;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.junit.Before;
import org.junit.Test;

public class DeleteAndToggleDailyEventUseCaseTest {

    private FakeDailyEventWriter writer;
    private CountingScheduleRefresher refresher;
    private DeleteDailyEventUseCase deleteUseCase;
    private SetDailyEventEnabledUseCase setEnabledUseCase;

    @Before
    public void setUp() {
        writer = new FakeDailyEventWriter();
        refresher = new CountingScheduleRefresher();
        deleteUseCase = new DeleteDailyEventUseCase(writer, refresher);
        setEnabledUseCase = new SetDailyEventEnabledUseCase(writer, refresher);
    }

    @Test
    public void deletePersistsAndRefreshes() throws Exception {
        deleteUseCase.execute(42L).get();

        assertEquals(List.of(42L), writer.deletedIds);
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void deleteWithNonPositiveIdIsRejectedWithoutWriteOrRefresh() {
        for (long invalidId : new long[]{0L, -3L}) {
            ExecutionException thrown = assertThrows(ExecutionException.class,
                    () -> deleteUseCase.execute(invalidId).get());
            assertTrue(thrown.getCause() instanceof IllegalArgumentException);
        }
        assertTrue(writer.deletedIds.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void setEnabledWithNonPositiveIdIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> setEnabledUseCase.execute(0L, false).get());

        assertTrue(thrown.getCause() instanceof IllegalArgumentException);
        assertTrue(writer.enabledChanges.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void deleteWriterFailureSkipsRefresh() {
        IllegalStateException failure = new IllegalStateException("boom");
        writer.failure = failure;

        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> deleteUseCase.execute(42L).get());

        assertEquals(failure, thrown.getCause());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void disablingEventPersistsFlagAndRefreshes() throws Exception {
        setEnabledUseCase.execute(7L, false).get();

        assertEquals(1, writer.enabledChanges.size());
        assertEquals(7L, writer.enabledChanges.get(0).id);
        assertEquals(Boolean.FALSE, writer.enabledChanges.get(0).enabled);
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void enablingEventPersistsFlagAndRefreshes() throws Exception {
        setEnabledUseCase.execute(7L, true).get();

        assertEquals(1, writer.enabledChanges.size());
        assertEquals(Boolean.TRUE, writer.enabledChanges.get(0).enabled);
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void setEnabledWriterFailureSkipsRefresh() {
        IllegalStateException failure = new IllegalStateException("boom");
        writer.failure = failure;

        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> setEnabledUseCase.execute(7L, false).get());

        assertEquals(failure, thrown.getCause());
        assertEquals(0, refresher.refreshCount);
    }

    private static final class EnabledChange {

        private final long id;
        private final boolean enabled;

        private EnabledChange(long id, boolean enabled) {
            this.id = id;
            this.enabled = enabled;
        }
    }

    private static final class CountingScheduleRefresher implements ScheduleRefresher {

        private int refreshCount;

        @Override
        public void refreshAsync() {
            refreshCount++;
        }
    }

    private static final class FakeDailyEventWriter implements DailyEventWriter {

        private final List<Long> deletedIds = new ArrayList<>();
        private final List<EnabledChange> enabledChanges = new ArrayList<>();
        private RuntimeException failure;

        @Override
        public CompletableFuture<DailyEvent> create(DailyEvent draft) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<Void> update(DailyEvent event) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<Void> delete(long id) {
            if (failure != null) {
                return failedFuture(failure);
            }
            deletedIds.add(id);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> setEnabled(long id, boolean enabled) {
            if (failure != null) {
                return failedFuture(failure);
            }
            enabledChanges.add(new EnabledChange(id, enabled));
            return CompletableFuture.completedFuture(null);
        }

        private static <T> CompletableFuture<T> failedFuture(Throwable throwable) {
            CompletableFuture<T> future = new CompletableFuture<>();
            future.completeExceptionally(throwable);
            return future;
        }
    }
}
