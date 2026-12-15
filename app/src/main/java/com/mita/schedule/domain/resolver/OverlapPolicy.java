package com.mita.schedule.domain.resolver;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.TimeRange;

import java.util.List;

public interface OverlapPolicy {

    @NonNull
    List<TimeRange> subtract(@NonNull TimeRange base, @NonNull List<TimeRange> blockers);
}
