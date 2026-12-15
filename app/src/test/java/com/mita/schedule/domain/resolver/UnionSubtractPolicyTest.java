package com.mita.schedule.domain.resolver;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.mita.schedule.domain.model.TimeRange;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

public class UnionSubtractPolicyTest {

    private UnionSubtractPolicy policy;

    @Before
    public void setUp() {
        policy = new UnionSubtractPolicy();
    }

    @Test
    public void subtractWithoutBlockersKeepsBase() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 17, 0),
                Collections.emptyList());

        assertEquals(Collections.singletonList(range(9, 0, 17, 0)), slices);
    }

    @Test
    public void subtractSingleBlockerCreatesTwoSlices() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 17, 0),
                Collections.singletonList(range(12, 0, 13, 0)));

        assertEquals(Arrays.asList(range(9, 0, 12, 0), range(13, 0, 17, 0)), slices);
    }

    @Test
    public void subtractMergesOverlappingBlockers() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 17, 0),
                Arrays.asList(range(12, 0, 14, 0), range(13, 0, 15, 0)));

        assertEquals(Arrays.asList(range(9, 0, 12, 0), range(15, 0, 17, 0)), slices);
    }

    @Test
    public void subtractMergesAdjacentBlockers() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 17, 0),
                Arrays.asList(range(13, 0, 14, 0), range(12, 0, 13, 0)));

        assertEquals(Arrays.asList(range(9, 0, 12, 0), range(14, 0, 17, 0)), slices);
    }

    @Test
    public void subtractExactMatchReturnsEmpty() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 12, 0),
                Collections.singletonList(range(9, 0, 12, 0)));

        assertTrue(slices.isEmpty());
    }

    @Test
    public void subtractFullCoverageReturnsEmpty() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 12, 0),
                Collections.singletonList(range(8, 0, 13, 0)));

        assertTrue(slices.isEmpty());
    }

    @Test
    public void subtractLeftOverlapTrimsStart() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 12, 0),
                Collections.singletonList(range(8, 0, 10, 0)));

        assertEquals(Collections.singletonList(range(10, 0, 12, 0)), slices);
    }

    @Test
    public void subtractRightOverlapTrimsEnd() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 12, 0),
                Collections.singletonList(range(11, 0, 13, 0)));

        assertEquals(Collections.singletonList(range(9, 0, 11, 0)), slices);
    }

    @Test
    public void subtractBlockerTouchingStartKeepsBase() {
        List<TimeRange> slices = policy.subtract(
                range(10, 0, 11, 0),
                Collections.singletonList(range(9, 0, 10, 0)));

        assertEquals(Collections.singletonList(range(10, 0, 11, 0)), slices);
    }

    @Test
    public void subtractBlockerTouchingEndKeepsBase() {
        List<TimeRange> slices = policy.subtract(
                range(10, 0, 11, 0),
                Collections.singletonList(range(11, 0, 12, 0)));

        assertEquals(Collections.singletonList(range(10, 0, 11, 0)), slices);
    }

    @Test
    public void subtractIgnoresBlockersOutsideBase() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 12, 0),
                Arrays.asList(range(7, 0, 8, 0), range(13, 0, 14, 0)));

        assertEquals(Collections.singletonList(range(9, 0, 12, 0)), slices);
    }

    @Test
    public void subtractHandlesUnsortedBlockers() {
        List<TimeRange> slices = policy.subtract(
                range(9, 0, 17, 0),
                Arrays.asList(range(14, 0, 15, 0), range(10, 0, 11, 0), range(12, 0, 13, 0)));

        assertEquals(Arrays.asList(
                range(9, 0, 10, 0),
                range(11, 0, 12, 0),
                range(13, 0, 14, 0),
                range(15, 0, 17, 0)), slices);
    }

    @Test
    public void subtractProducesSlicesWithinBase() {
        TimeRange base = range(9, 0, 12, 0);
        List<TimeRange> slices = policy.subtract(base, Arrays.asList(
                range(8, 0, 9, 30),
                range(10, 0, 10, 30),
                range(11, 59, 13, 0)));

        assertEquals(Arrays.asList(range(9, 30, 10, 0), range(10, 30, 11, 59)), slices);
        for (TimeRange slice : slices) {
            assertTrue(slice.getStart().isBefore(slice.getEnd()));
            assertFalse(slice.getStart().isBefore(base.getStart()));
            assertFalse(slice.getEnd().isAfter(base.getEnd()));
        }
    }

    private static TimeRange range(int startHour, int startMinute, int endHour, int endMinute) {
        return new TimeRange(LocalTime.of(startHour, startMinute), LocalTime.of(endHour, endMinute));
    }
}
