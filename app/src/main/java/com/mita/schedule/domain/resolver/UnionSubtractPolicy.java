package com.mita.schedule.domain.resolver;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.TimeRange;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class UnionSubtractPolicy implements OverlapPolicy {

    @Override
    @NonNull
    public List<TimeRange> subtract(@NonNull TimeRange base, @NonNull List<TimeRange> blockers) {
        Objects.requireNonNull(base, "base must not be null");
        Objects.requireNonNull(blockers, "blockers must not be null");

        List<TimeRange> merged = union(blockers);
        List<TimeRange> slices = new ArrayList<>();
        LocalTime cursor = base.getStart();
        for (TimeRange blocker : merged) {
            if (!blocker.getEnd().isAfter(cursor)) {
                continue;
            }
            if (!blocker.getStart().isBefore(base.getEnd())) {
                break;
            }
            if (blocker.getStart().isAfter(cursor)) {
                slices.add(new TimeRange(cursor, blocker.getStart()));
            }
            cursor = blocker.getEnd();
            if (!cursor.isBefore(base.getEnd())) {
                break;
            }
        }
        if (cursor.isBefore(base.getEnd())) {
            slices.add(new TimeRange(cursor, base.getEnd()));
        }
        return Collections.unmodifiableList(slices);
    }

    @NonNull
    private static List<TimeRange> union(@NonNull List<TimeRange> ranges) {
        List<TimeRange> sorted = new ArrayList<>(ranges.size());
        for (TimeRange range : ranges) {
            sorted.add(Objects.requireNonNull(range, "blocker must not be null"));
        }
        sorted.sort(Comparator.comparing(TimeRange::getStart).thenComparing(TimeRange::getEnd));

        List<TimeRange> merged = new ArrayList<>();
        for (TimeRange range : sorted) {
            if (!merged.isEmpty()) {
                TimeRange last = merged.get(merged.size() - 1);
                if (!range.getStart().isAfter(last.getEnd())) {
                    LocalTime end = last.getEnd().isAfter(range.getEnd())
                            ? last.getEnd() : range.getEnd();
                    merged.set(merged.size() - 1, new TimeRange(last.getStart(), end));
                    continue;
                }
            }
            merged.add(range);
        }
        return merged;
    }
}
