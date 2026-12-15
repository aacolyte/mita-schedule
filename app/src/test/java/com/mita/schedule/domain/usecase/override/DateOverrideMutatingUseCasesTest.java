package com.mita.schedule.domain.usecase.override;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.repository.DateOverrideWriter;
import com.mita.schedule.domain.scheduler.ScheduleRefresher;
import com.mita.schedule.domain.validation.ValidationException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import org.junit.Before;
import org.junit.Test;

public class DateOverrideMutatingUseCasesTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 15);

    private FakeDateOverrideWriter writer;
    private CountingScheduleRefresher refresher;
    private CreateDateOverrideUseCase createUseCase;
    private UpdateDateOverrideUseCase updateUseCase;
    private DeleteDateOverrideUseCase deleteUseCase;

    @Before
    public void setUp() {
        writer = new FakeDateOverrideWriter();
        refresher = new CountingScheduleRefresher();
        createUseCase = new CreateDateOverrideUseCase(writer, refresher);
        updateUseCase = new UpdateDateOverrideUseCase(writer, refresher);
        deleteUseCase = new DeleteDateOverrideUseCase(writer, refresher);
    }

    @Test
    public void createValidOverridePersistsDraftAndRefreshes() throws Exception {
        DateOverrideEvent saved = createUseCase.execute(
                DATE, "  Dentist  ", LocalTime.of(14, 0), LocalTime.of(15, 0)).get();

        assertEquals(1L, saved.getId());
        assertEquals(DATE, saved.getDate());
        assertEquals("Dentist", saved.getTitle());
        assertEquals(1, writer.created.size());
        assertEquals(0L, writer.created.get(0).getId());
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void createWithNullDateIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> createUseCase.execute(
                        null, "Dentist", LocalTime.of(14, 0), LocalTime.of(15, 0)).get());

        assertTrue(thrown.getCause() instanceof NullPointerException);
        assertTrue(writer.created.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void createWithBlankTitleIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> createUseCase.execute(
                        DATE, " ", LocalTime.of(14, 0), LocalTime.of(15, 0)).get());

        assertEquals(ValidationException.Reason.TITLE_REQUIRED,
                ((ValidationException) thrown.getCause()).getReason());
        assertTrue(writer.created.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void createWithReversedRangeIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> createUseCase.execute(
                        DATE, "Dentist", LocalTime.of(15, 0), LocalTime.of(14, 0)).get());

        assertEquals(ValidationException.Reason.INVALID_TIME_RANGE,
                ((ValidationException) thrown.getCause()).getReason());
        assertTrue(writer.created.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void createWriterFailureSkipsRefresh() {
        IllegalStateException failure = new IllegalStateException("boom");
        writer.failure = failure;

        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> createUseCase.execute(
                        DATE, "Dentist", LocalTime.of(14, 0), LocalTime.of(15, 0)).get());

        assertEquals(failure, thrown.getCause());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void updateValidOverridePersistsAndRefreshes() throws Exception {
        updateUseCase.execute(9L, DATE, "Dentist",
                LocalTime.of(16, 0), LocalTime.of(17, 0)).get();

        assertEquals(1, writer.updated.size());
        assertEquals(9L, writer.updated.get(0).getId());
        assertEquals(LocalTime.of(16, 0), writer.updated.get(0).getStartTime());
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void updateWithNonPositiveIdIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> updateUseCase.execute(0L, DATE, "Dentist",
                        LocalTime.of(16, 0), LocalTime.of(17, 0)).get());

        assertTrue(thrown.getCause() instanceof IllegalArgumentException);
        assertTrue(writer.updated.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void deletePersistsAndRefreshes() throws Exception {
        deleteUseCase.execute(9L).get();

        assertEquals(List.of(9L), writer.deletedIds);
        assertEquals(1, refresher.refreshCount);
    }

    @Test
    public void deleteWithNonPositiveIdIsRejectedWithoutWriteOrRefresh() {
        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> deleteUseCase.execute(0L).get());

        assertTrue(thrown.getCause() instanceof IllegalArgumentException);
        assertTrue(writer.deletedIds.isEmpty());
        assertEquals(0, refresher.refreshCount);
    }

    @Test
    public void deleteWriterFailureSkipsRefresh() {
        IllegalStateException failure = new IllegalStateException("boom");
        writer.failure = failure;

        ExecutionException thrown = assertThrows(ExecutionException.class,
                () -> deleteUseCase.execute(9L).get());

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

    private static final class FakeDateOverrideWriter implements DateOverrideWriter {

        private final List<DateOverrideEvent> created = new ArrayList<>();
        private final List<DateOverrideEvent> updated = new ArrayList<>();
        private final List<Long> deletedIds = new ArrayList<>();
        private RuntimeException failure;
        private long nextId = 1L;

        @Override
        public CompletableFuture<DateOverrideEvent> create(DateOverrideEvent draft) {
            if (failure != null) {
                return failedFuture(failure);
            }
            created.add(draft);
            return CompletableFuture.completedFuture(draft.withId(nextId++));
        }

        @Override
        public CompletableFuture<Void> update(DateOverrideEvent event) {
            if (failure != null) {
                return failedFuture(failure);
            }
            updated.add(event);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> delete(long id) {
            if (failure != null) {
                return failedFuture(failure);
            }
            deletedIds.add(id);
            return CompletableFuture.completedFuture(null);
        }

        private static <T> CompletableFuture<T> failedFuture(Throwable throwable) {
            CompletableFuture<T> future = new CompletableFuture<>();
            future.completeExceptionally(throwable);
            return future;
        }
    }
}
