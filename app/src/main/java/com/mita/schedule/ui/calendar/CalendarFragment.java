package com.mita.schedule.ui.calendar;

import android.graphics.Outline;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.snackbar.Snackbar;
import com.mita.schedule.MainActivity;
import com.mita.schedule.R;
import com.mita.schedule.databinding.FragmentCalendarBinding;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.model.DaySchedule;
import com.mita.schedule.domain.model.EffectiveEvent;
import com.mita.schedule.domain.model.EffectiveSource;
import com.mita.schedule.ui.common.ExactAlarmPermissionPrompter;
import com.mita.schedule.ui.daily.DailyScrollEffects;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class CalendarFragment extends Fragment {

    public static final String TAG = "CalendarFragment";

    private static final String DATE_PICKER_TAG = "calendar_date_picker";
    private static final float SCROLL_EPSILON_PX = 0.5f;

    @Nullable
    private FragmentCalendarBinding binding;
    @NonNull
    private CalendarViewModel viewModel;
    @Nullable
    private EffectiveEventAdapter adapter;
    @Nullable
    private LocalDate selectedDate;
    @Nullable
    private Snackbar exactAlarmSnackbar;
    private boolean loading = true;
    private boolean hasEvents;
    private int headerCollapseDistancePx;
    private int topControlFadeDistancePx;
    private int recyclerCollapseTravelPx;
    private int lastAppliedScrollPx = Integer.MIN_VALUE;

    private final RecyclerView.OnScrollListener calendarScrollListener =
            new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    applyScrollEffects(false);
                }
            };

    private final ViewTreeObserver.OnGlobalLayoutListener calendarGlobalLayoutListener =
            () -> applyScrollEffects(false);

    @Nullable
    private ViewTreeObserver liveLayoutObserver;

    private final View.OnAttachStateChangeListener calendarAttachStateListener =
            new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View view) {
                    registerCalendarGlobalLayoutListener(view.getViewTreeObserver());
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View view) {
                    unregisterCalendarGlobalLayoutListener();
                }
            };

    private void registerCalendarGlobalLayoutListener(@NonNull ViewTreeObserver observer) {
        if (liveLayoutObserver != null) {
            return;
        }
        liveLayoutObserver = observer;
        observer.addOnGlobalLayoutListener(calendarGlobalLayoutListener);
    }

    private void unregisterCalendarGlobalLayoutListener() {
        ViewTreeObserver observer = liveLayoutObserver;
        if (observer != null) {
            observer.removeOnGlobalLayoutListener(calendarGlobalLayoutListener);
            liveLayoutObserver = null;
        }
    }

    private static int resolveScrollPx(@NonNull RecyclerView recyclerView) {
        return Math.max(0, recyclerView.computeVerticalScrollOffset());
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MainActivity activity = (MainActivity) requireActivity();
        viewModel = new ViewModelProvider(this, activity.getViewModelFactory())
                .get(CalendarViewModel.class);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCalendarBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new EffectiveEventAdapter(this::onEffectiveEventClicked);
        binding.recyclerEffective.setAdapter(adapter);
        binding.buttonPickDate.setOnClickListener(v -> openDatePicker());
        binding.fabAddOverride.setOnClickListener(v -> showCreateOverrideDialog());

        headerCollapseDistancePx = dpToPx(DailyScrollEffects.COLLAPSE_DISTANCE_DP);
        topControlFadeDistancePx = dpToPx(DailyScrollEffects.SUBTITLE_FADE_DISTANCE_DP);
        recyclerCollapseTravelPx = dpToPx(24f);
        binding.recyclerEffective.addOnScrollListener(calendarScrollListener);
        applyListCornerRadius(binding.recyclerEffective);
        View root = binding.getRoot();
        root.addOnAttachStateChangeListener(calendarAttachStateListener);
        if (root.isAttachedToWindow()) {
            registerCalendarGlobalLayoutListener(root.getViewTreeObserver());
        }
        applyScrollEffects(true);

        viewModel.getSelectedDate().observe(getViewLifecycleOwner(), this::renderSelectedDate);
        viewModel.getLoading().observe(getViewLifecycleOwner(), this::renderLoading);
        viewModel.getSchedule().observe(getViewLifecycleOwner(), this::renderSchedule);
        viewModel.getMessages().observe(getViewLifecycleOwner(), messageEvent -> {
            Integer messageResource = messageEvent.getContentIfNotHandled();
            FragmentCalendarBinding localBinding = binding;
            if (messageResource != null && localBinding != null) {
                Snackbar.make(localBinding.getRoot(), messageResource, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        promptExactAlarmPermissionIfNeeded();
        Fragment restoredPicker = getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG);
        if (restoredPicker instanceof MaterialDatePicker<?>) {
            attachRestoredDatePicker(restoredPicker);
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden) {
            dismissExactAlarmSnackbar();
            applyBackgroundParallax(DailyScrollEffects.backgroundOffsetForScroll(0));
        } else {
            applyScrollEffects(true);
            promptExactAlarmPermissionIfNeeded();
        }
    }

    private void promptExactAlarmPermissionIfNeeded() {
        dismissExactAlarmSnackbar();
        // Tab switching uses hide()/show(), which does not pause/resume this
        // fragment; never prompt from a hidden view - onHiddenChanged(false)
        // prompts when the tab becomes visible again.
        if (isHidden()) {
            return;
        }
        FragmentCalendarBinding localBinding = binding;
        if (localBinding == null) {
            return;
        }
        MainActivity activity = (MainActivity) requireActivity();
        exactAlarmSnackbar = ExactAlarmPermissionPrompter.promptIfNeeded(
                localBinding.getRoot(), activity.getAlarmScheduler());
    }

    private void dismissExactAlarmSnackbar() {
        Snackbar current = exactAlarmSnackbar;
        if (current != null) {
            current.dismiss();
            exactAlarmSnackbar = null;
        }
    }

    @Override
    public void onDestroyView() {
        dismissExactAlarmSnackbar();
        FragmentCalendarBinding localBinding = binding;
        if (localBinding != null) {
            unregisterCalendarGlobalLayoutListener();
            localBinding.getRoot().removeOnAttachStateChangeListener(calendarAttachStateListener);
            localBinding.recyclerEffective.removeOnScrollListener(calendarScrollListener);
            localBinding.recyclerEffective.setAdapter(null);
        }
        applyBackgroundParallax(DailyScrollEffects.backgroundOffsetForScroll(0));
        lastAppliedScrollPx = Integer.MIN_VALUE;
        binding = null;
        adapter = null;
        selectedDate = null;
        loading = true;
        hasEvents = false;
        super.onDestroyView();
    }

    private void applyScrollEffects(boolean force) {
        FragmentCalendarBinding localBinding = binding;
        if (localBinding == null) {
            return;
        }
        int scrollPx = resolveScrollPx(localBinding.recyclerEffective);
        if (!force && Math.abs(scrollPx - lastAppliedScrollPx) < SCROLL_EPSILON_PX) {
            return;
        }
        lastAppliedScrollPx = scrollPx;

        float collapseProgress = DailyScrollEffects.progressForScroll(scrollPx, headerCollapseDistancePx);
        float controlProgress = clamp01(DailyScrollEffects.subtitleProgressForScroll(
                scrollPx, topControlFadeDistancePx));
        float controlAlpha = 1f - controlProgress;
        float controlTranslation = DailyScrollEffects.subtitleTranslationForScroll(
                scrollPx, topControlFadeDistancePx);

        View selectDateControl = localBinding.buttonPickDate;
        selectDateControl.setAlpha(controlAlpha);
        selectDateControl.setTranslationY(controlTranslation);
        boolean controlVisible = controlAlpha > 0.01f;
        selectDateControl.setClickable(controlVisible);
        selectDateControl.setEnabled(controlVisible);

        View dateTitle = localBinding.textSelectedDate;
        float titleScale = DailyScrollEffects.titleScaleForScroll(scrollPx, headerCollapseDistancePx);
        dateTitle.setPivotX(0f);
        dateTitle.setPivotY(dateTitle.getHeight() / 2f);
        dateTitle.setScaleX(titleScale);
        dateTitle.setScaleY(titleScale);
        dateTitle.setTranslationY(controlTranslation * 0.55f);

        localBinding.recyclerEffective.setTranslationY(-collapseProgress * recyclerCollapseTravelPx);

        if (!isHidden()) {
            applyBackgroundParallax(DailyScrollEffects.backgroundOffsetForScroll(scrollPx));
        }
    }

    private void applyListCornerRadius(@NonNull View view) {
        int radius = dpToPx(16f);
        Rect bounds = new Rect();
        ViewOutlineProvider outlineProvider = new ViewOutlineProvider() {
            @Override
            public void getOutline(@NonNull View view, @NonNull Outline outline) {
                bounds.set(0, 0, view.getWidth(), view.getHeight());
                outline.setRoundRect(bounds, (float) radius);
            }
        };
        view.setOutlineProvider(outlineProvider);
    }

    private void applyBackgroundParallax(float offsetPx) {
        FragmentActivity activity = getActivity();
        if (activity instanceof MainActivity) {
            ((MainActivity) activity).setTileBackgroundParallaxOffset(offsetPx);
        }
    }

    private void renderSelectedDate(@Nullable LocalDate date) {
        FragmentCalendarBinding localBinding = binding;
        if (localBinding == null || date == null) {
            return;
        }
        selectedDate = date;
        localBinding.textSelectedDate.setText(
                DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH).format(date));
    }

    private void renderLoading(@Nullable Boolean isLoading) {
        loading = Boolean.TRUE.equals(isLoading);
        updateContentVisibility();
    }

    private void renderSchedule(@Nullable DaySchedule schedule) {
        List<EffectiveEvent> events =
                schedule == null ? Collections.emptyList() : schedule.getEvents();
        if (adapter != null) {
            adapter.submitList(events);
        }
        hasEvents = !events.isEmpty();
        updateContentVisibility();
    }

    private void updateContentVisibility() {
        FragmentCalendarBinding localBinding = binding;
        if (localBinding == null) {
            return;
        }
        if (loading) {
            localBinding.progressLoading.setVisibility(View.VISIBLE);
            localBinding.recyclerEffective.setVisibility(View.GONE);
            localBinding.emptyView.setVisibility(View.GONE);
            return;
        }
        localBinding.progressLoading.setVisibility(View.GONE);
        localBinding.recyclerEffective.setVisibility(hasEvents ? View.VISIBLE : View.GONE);
        localBinding.emptyView.setVisibility(hasEvents ? View.GONE : View.VISIBLE);
        if (!loading && !hasEvents) {
            lastAppliedScrollPx = Integer.MIN_VALUE;
            applyScrollEffects(true);
        }
    }

    private void openDatePicker() {
        LocalDate date = selectedDate;
        if (date == null) {
            date = viewModel.getSelectedDate().getValue();
        }
        if (date == null) {
            return;
        }
        if (getChildFragmentManager().findFragmentByTag(DATE_PICKER_TAG) != null) {
            return;
        }
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.date_picker_title)
                .setSelection(toUtcSelectionMillis(date))
                .build();
        attachDatePickerListener(picker);
        picker.show(getChildFragmentManager(), DATE_PICKER_TAG);
    }

    private void attachDatePickerListener(@NonNull MaterialDatePicker<Long> picker) {
        picker.clearOnPositiveButtonClickListeners();
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection == null) {
                return;
            }
            viewModel.setSelectedDate(fromUtcSelectionMillis(selection));
        });
    }

    @SuppressWarnings("unchecked")
    private void attachRestoredDatePicker(@NonNull Fragment fragment) {
        attachDatePickerListener((MaterialDatePicker<Long>) fragment);
    }

    private void showCreateOverrideDialog() {
        LocalDate date = selectedDate;
        if (date == null) {
            date = viewModel.getSelectedDate().getValue();
        }
        if (date == null) {
            return;
        }
        showOverrideDialog(OverrideEditDialogFragment.newInstance(date));
    }

    private void onEffectiveEventClicked(@NonNull EffectiveEvent event) {
        if (event.getSource() != EffectiveSource.OVERRIDE) {
            return;
        }
        DateOverrideEvent override = DateOverrideEvent.draft(
                event.getDate(), event.getTitle(),
                event.getStartTime(), event.getEndTime())
                .withId(event.getSourceId());
        showOverrideDialog(OverrideEditDialogFragment.newInstance(override));
    }

    private void showOverrideDialog(@NonNull OverrideEditDialogFragment dialog) {
        if (getChildFragmentManager().findFragmentByTag(OverrideEditDialogFragment.TAG) != null) {
            return;
        }
        dialog.show(getChildFragmentManager(), OverrideEditDialogFragment.TAG);
    }

    private int dpToPx(float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static long toUtcSelectionMillis(@NonNull LocalDate date) {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    @NonNull
    private static LocalDate fromUtcSelectionMillis(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate();
    }
}