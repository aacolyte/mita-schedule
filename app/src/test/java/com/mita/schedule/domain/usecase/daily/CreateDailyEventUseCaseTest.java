package com.mita.schedule.domain.usecase.daily;

import static org.junit.Assert.assertEquals;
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

public class CreateDailyEventUseCaseTest {

    private FakeDailyEventWriter writer;
    private CountingScheduleRefresher refresher;
    private CreateDailyEventUseCase useCase;

    @Before
    public void setUp() {
        writer = new FakeDailyEventWriter();
        refresher = new CountingScheduleRefresher();
        useCase = new CreateDailyEventUseCase(writer, refresher);
    }

    @Test
    public void validInputPersistsDraftAndRefreshes() throws Exception {
        DailyEvent saved = useCase.execute(
                "  Work  ", LocalTime.of(9, 0), LocalTime.of(10, 0)).get();

        assertEquals(1L, saved.getId());
        assertEquals("Work", saved.getTitle());
        assertEquals(LocalTime.of(9, 0), saved.getStartTime());
        assertEquals(LocalTime.of(10, 0), saved.getEndTime());
        assertTrue(saved.isEnabled());
        assertEquals(1, writer.created.size());
        assertEquals(0L, writer.created.get(0).getId());
        assertEquals("Work", writer.created.get(0).getTitle());
        assertTrue(writer.created.get(0).isEnabled());
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void nullTitleIsRejected() {
        assertValidationFailure(useCase.execute(null, LocalTime.of(9, 0), LocalTime.of(10, 0)),
                ValidationException.Reason.TITLE_REQUIRED);
    }

    @Test
    public void blankTitleIsRejected() {
        assertValidationFailure(useCase.execute("   ", LocalTime.of(9, 0), LocalTime.of(10, 0)),
                ValidationException.Reason.TITLE_REQUIRED);
    }

    @Test
    public void tooLongTitleIsRejected() {
        String title = repeat('a', 121);

        assertValidationFailure(useCase.execute(title, LocalTime.of(9, 0), LocalTime.of(10, 0)),
                ValidationException.Reason.TITLE_REQUIRED);
    }

    @Test
    public void nullTimesAreRejected() {
        assertValidationFailure(useCase.execute("Work", null, LocalTime.of(10, 0)),
                ValidationException.Reason.INVALID_TIME_RANGE);
        assertValidationFailure(useCase.execute("Work", LocalTime.of(9, 0), null),
                ValidationException.Reason.INVALID_TIME_RANGE);
    }

    @Test
    public void endNotAfterStartIsRejected() {
        assertValidationFailure(useCase.execute("Work", LocalTime.of(10, 0), LocalTime.of(10, 0)),
                ValidationException.Reason.INVALID_TIME_RANGE);
        assertValidationFailure(useCase.execute("Work", LocalTime.of(10, 0), LocalTime.of(9, 0)),
                ValidationException.Reason.INVALID_TIME_RANGE);
    }

    @Test
    public void writerFailureSkipsRefresh() {
        IllegalStateException failure = new IllegalStateException("boom");
        writer.failure = failure;

        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> useCase.execute("Work", LocalTime.of(9, 0), LocalTime.of(10, 0)).get());

        assertEquals(failure, thrown.getCause());
        assertEquals(0, refresher.refreshCount);
    }

    private void assertValidationFailure(CompletableFuture<DailyEvent> future,
                                         ValidationException.Reason reason) {
        ExecutionException thrown = assertThrows(ExecutionException.class, future::get);

        assertTrue(thrown.getCause() instanceof ValidationException);
        assertEquals(reason, ((ValidationException) thrown.getCause()).getReason());
        assertEquals(0, writer.created.size());
        assertEquals(0, refresher.refreshCount);
    }

    private static String repeat(char value, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(value);
        }
        return builder.toString();
    }

    private static final class CountingScheduleRefresher implements ScheduleRefresher {

        private int refreshCount;

        @Override
        public void refreshAsync() {
            refreshCount++;
        }
    }

    private static final class FakeDailyEventWriter implements DailyEventWriter {

        private final List<DailyEvent> created = new ArrayList<>();
        private RuntimeException failure;
        private long nextId = 1L;

        @Override
        public CompletableFuture<DailyEvent> create(DailyEvent draft) {
            if (failure != null) {
                return failedFuture(failure);
            }
            created.add(draft);
            return CompletableFuture.completedFuture(draft.withId(nextId++));
        }

        @Override
        public CompletableFuture<Void> update(DailyEvent event) {
            throw new UnsupportedOperationException();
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
