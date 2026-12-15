package com.mita.schedule.domain.usecase.daily;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.repository.DailyEventWriter;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;
import com.mita.schedule.domain.validation.ValidationException;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.junit.Before;
import org.junit.Test;

public class UpdateDailyEventUseCaseTest {

    private FakeDailyEventWriter writer;
    private CountingScheduleRefresher refresher;
    private UpdateDailyEventUseCase useCase;

    @Before
    public void setUp() {
        writer = new FakeDailyEventWriter();
        refresher = new CountingScheduleRefresher();
        useCase = new UpdateDailyEventUseCase(writer, refresher);
    }

    @Test
    public void validInputUpdatesEventAndRefreshes() throws Exception {
        useCase.execute(7L, "  Gym  ", LocalTime.of(18, 0), LocalTime.of(19, 0), false).get();

        assertEquals(1, writer.updated.size());
        DailyEvent updated = writer.updated.get(0);
        assertEquals(7L, updated.getId());
        assertEquals("Gym", updated.getTitle());
        assertEquals(LocalTime.of(18, 0), updated.getStartTime());
        assertEquals(LocalTime.of(19, 0), updated.getEndTime());
        assertFalse(updated.isEnabled());
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void nonPositiveIdIsRejectedWithoutWriteOrRefresh() {
        for (long invalidId : new long[]{0L, -1L}) {
            ExecutionException thrown = assertThrows(ExecutionException.class,
                    () -> useCase.execute(invalidId, "Gym",
                            LocalTime.of(18, 0), LocalTime.of(19, 0), true).get());
            assertTrue(thrown.getCause() instanceof IllegalArgumentException);
        }
        assertTrue(writer.updated.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void blankTitleIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> useCase.execute(7L, "   ",
                        LocalTime.of(18, 0), LocalTime.of(19, 0), true).get());

        assertTrue(thrown.getCause() instanceof ValidationException);
        assertEquals(ValidationException.Reason.TITLE_REQUIRED,
                ((ValidationException) thrown.getCause()).getReason());
        assertTrue(writer.updated.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void endNotAfterStartIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> useCase.execute(7L, "Gym",
                        LocalTime.of(19, 0), LocalTime.of(19, 0), true).get());

        assertTrue(thrown.getCause() instanceof ValidationException);
        assertEquals(ValidationException.Reason.INVALID_TIME_RANGE,
                ((ValidationException) thrown.getCause()).getReason());
        assertTrue(writer.updated.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void writerFailureSkipsRefresh() {
        IllegalStateException failure = new IllegalStateException("boom");
        writer.failure = failure;

        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> useCase.execute(7L, "Gym",
                        LocalTime.of(18, 0), LocalTime.of(19, 0), true).get());

        assertEquals(failure, thrown.getCause());
        assertEquals(0, refresher.refreshCount);
    }

    private static final class CountingScheduleRefresher implements ScheduleRefresher {

        private int refreshCount;

        @Override
        public void refreshAsync() {
            refreshCount++;
        }
    }

    private static final class FakeDailyEventWriter implements DailyEventWriter {

        private final List<DailyEvent> updated = new ArrayList<>();
        private RuntimeException failure;

        @Override
        public CompletableFuture<DailyEvent> create(DailyEvent draft) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<Void> update(DailyEvent event) {
            if (failure != null) {
                return failedFuture(failure);
            }
            updated.add(event);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> delete(long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public CompletableFuture<Void> setEnabled(long id, boolean enabled) {
            throw new UnsupportedOperationException();
        }

        private static <T> CompletableFuture<T> failedFuture(Throwable throwable) {
            CompletableFuture<T> future = new CompletableFuture<>();
            future.completeExceptionally(throwable);
            return future;
        }
    }
}
