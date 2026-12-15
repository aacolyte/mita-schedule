package com.mita.schedule.ui.calendar;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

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

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class CalendarFragment extends Fragment {

    public static final String TAG = "CalendarFragment";

    private static final String DATE_PICKER_TAG = "calendar_date_picker";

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

        viewModel.getSelectedDate().observe(getViewLifecycleOwner(), this::renderSelectedDate);
        viewModel.getLoading().observe(getViewLifecycleOwner(), this::renderLoading);
        viewModel.getSchedule().observe(getViewLifecycleOwner(), this::renderSchedule);
        viewModel.getMessages().observe(getViewLifecycleOwner(), messageEvent -> {
            Integer messageResource = messageEvent.getContentIfNotHandled();
            if (messageResource != null && binding != null) {
                Snackbar.make(binding.getRoot(), messageResource, Snackbar.LENGTH_LONG).show();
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
        } else {
            promptExactAlarmPermissionIfNeeded();
        }
    }

    private void promptExactAlarmPermissionIfNeeded() {
        dismissExactAlarmSnackbar();
        // Tab switching uses hide()/show(), which does not pause/resume this
        // fragment; never prompt from a hidden view — onHiddenChanged(false)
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
            localBinding.recyclerEffective.setAdapter(null);
        }
        binding = null;
        adapter = null;
        selectedDate = null;
        loading = true;
        hasEvents = false;
        super.onDestroyView();
    }

    private void renderSelectedDate(@Nullable LocalDate date) {
        if (binding == null || date == null) {
            return;
        }
        selectedDate = date;
        binding.textSelectedDate.setText(
                DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
                        .withLocale(Locale.getDefault())
                        .format(date));
    }

    private void renderLoading(@Nullable Boolean isLoading) {
        if (binding == null) {
            return;
        }
        loading = Boolean.TRUE.equals(isLoading);
        updateContentVisibility();
    }

    private void renderSchedule(@Nullable DaySchedule schedule) {
        if (binding == null) {
            return;
        }
        List<EffectiveEvent> events =
                schedule == null ? Collections.emptyList() : schedule.getEvents();
        if (adapter != null) {
            adapter.submitList(events);
        }
        hasEvents = !events.isEmpty();
        updateContentVisibility();
    }

    private void updateContentVisibility() {
        if (binding == null) {
            return;
        }
        if (loading) {
            binding.progressLoading.setVisibility(View.VISIBLE);
            binding.recyclerEffective.setVisibility(View.GONE);
            binding.emptyView.setVisibility(View.GONE);
            return;
        }
        binding.progressLoading.setVisibility(View.GONE);
        binding.recyclerEffective.setVisibility(hasEvents ? View.VISIBLE : View.GONE);
        binding.emptyView.setVisibility(hasEvents ? View.GONE : View.VISIBLE);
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

    private static long toUtcSelectionMillis(@NonNull LocalDate date) {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    @NonNull
    private static LocalDate fromUtcSelectionMillis(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate();
    }
}
