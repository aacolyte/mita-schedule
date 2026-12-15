package com.mita.schedule.domain.resolver;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.TimeRange;

import java.util.List;

public interface OverlapPolicy {

    /**
     * Subtracts the union of {@code blockers} from the half-open {@code base} interval.
     *
     * <p>{@code blockers} may be unordered and may overlap or touch one another. Implementations
     * must return non-zero-length slices that lie within {@code base} and never intersect any
     * blocker.</p>
     */
    @NonNull
    List<TimeRange> subtract(@NonNull TimeRange base, @NonNull List<TimeRange> blockers);
}
