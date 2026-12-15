package com.mita.schedule.domain.resolver;

import androidx.annotation.NonNull;

import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.model.EffectiveEvent;
import com.mita.schedule.domain.model.EffectiveSource;
import com.mita.schedule.domain.model.TimeRange;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class EffectiveScheduleResolver {

    private final OverlapPolicy overlapPolicy;

    public EffectiveScheduleResolver(@NonNull OverlapPolicy overlapPolicy) {
        this.overlapPolicy = Objects.requireNonNull(overlapPolicy, "overlapPolicy must not be null");
    }

    @NonNull
    public DaySchedule resolve(@NonNull LocalDate date,
                               @NonNull List<DailyEvent> dailyEvents,
                               @NonNull List<DateOverrideEvent> overrides) {
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(dailyEvents, "dailyEvents must not be null");
        Objects.requireNonNull(overrides, "overrides must not be null");

        List<DateOverrideEvent> applicable = new ArrayList<>();
        List<TimeRange> rawBlockers = new ArrayList<>();
        for (DateOverrideEvent override : overrides) {
            Objects.requireNonNull(override, "override must not be null");
            if (date.equals(override.getDate())) {
                applicable.add(override);
                rawBlockers.add(new TimeRange(override.getStartTime(), override.getEndTime()));
            }
        }
        List<TimeRange> blockers = Collections.unmodifiableList(rawBlockers);

        List<EffectiveEvent> result = new ArrayList<>();
        for (DailyEvent daily : dailyEvents) {
            Objects.requireNonNull(daily, "dailyEvent must not be null");
            if (!daily.isEnabled()) {
                continue;
            }
            TimeRange base = new TimeRange(daily.getStartTime(), daily.getEndTime());
            for (TimeRange slice : overlapPolicy.subtract(base, blockers)) {
                result.add(new EffectiveEvent(date, daily.getTitle(),
                        slice.getStart(), slice.getEnd(),
                        EffectiveSource.DAILY, daily.getId()));
            }
        }
        for (DateOverrideEvent override : applicable) {
            result.add(new EffectiveEvent(date, override.getTitle(),
                    override.getStartTime(), override.getEndTime(),
                    EffectiveSource.OVERRIDE, override.getId()));
        }
        return new DaySchedule(date, result);
    }
}
