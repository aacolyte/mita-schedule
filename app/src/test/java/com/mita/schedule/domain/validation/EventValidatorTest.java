package com.mita.schedule.domain.validation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.mita.schedule.domain.validation.ValidationException.Reason;

import java.time.LocalTime;

import org.junit.Test;

public class EventValidatorTest {

    @Test
    public void validTitleIsAccepted() {
        EventValidator.requireValidTitle("Work");
    }

    @Test
    public void titleWithSurroundingWhitespaceIsAccepted() {
        EventValidator.requireValidTitle("  Work  ");
    }

    @Test
    public void titleAtMaxLengthIsAccepted() {
        EventValidator.requireValidTitle(repeat('a', 120));
    }

    @Test
    public void nullTitleThrowsTitleRequired() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventValidator.requireValidTitle(null));

        assertEquals(Reason.TITLE_REQUIRED, exception.getReason());
    }

    @Test
    public void blankTitleThrowsTitleRequired() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventValidator.requireValidTitle("   "));

        assertEquals(Reason.TITLE_REQUIRED, exception.getReason());
    }

    @Test
    public void tooLongTitleThrowsTitleRequired() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventValidator.requireValidTitle(repeat('a', 121)));

        assertEquals(Reason.TITLE_REQUIRED, exception.getReason());
    }

    @Test
    public void validTimeRangeIsAccepted() {
        EventValidator.requireValidTimeRange(LocalTime.of(9, 0), LocalTime.of(10, 0));
    }

    @Test
    public void nullStartThrowsInvalidTimeRange() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventValidator.requireValidTimeRange(null, LocalTime.of(10, 0)));

        assertEquals(Reason.INVALID_TIME_RANGE, exception.getReason());
    }

    @Test
    public void nullEndThrowsInvalidTimeRange() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventValidator.requireValidTimeRange(LocalTime.of(9, 0), null));

        assertEquals(Reason.INVALID_TIME_RANGE, exception.getReason());
    }

    @Test
    public void equalStartAndEndThrowsInvalidTimeRange() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventValidator.requireValidTimeRange(LocalTime.of(9, 0), LocalTime.of(9, 0)));

        assertEquals(Reason.INVALID_TIME_RANGE, exception.getReason());
    }

    @Test
    public void reversedRangeThrowsInvalidTimeRange() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventValidator.requireValidTimeRange(LocalTime.of(10, 0), LocalTime.of(9, 0)));

        assertEquals(Reason.INVALID_TIME_RANGE, exception.getReason());
    }

    @Test
    public void validationExceptionExposesReason() {
        ValidationException exception = new ValidationException(Reason.INVALID_TIME_RANGE);

        assertEquals(Reason.INVALID_TIME_RANGE, exception.getReason());
    }

    private static String repeat(char character, int count) {
        StringBuilder builder = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            builder.append(character);
        }
        return builder.toString();
    }
}
