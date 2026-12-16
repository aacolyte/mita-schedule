package com.mita.schedule.ui.calendar;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.mita.schedule.MainActivity;
import com.mita.schedule.R;
import com.mita.schedule.databinding.DialogEditOverrideEventBinding;
import com.mita.schedule.domain.model.DateOverrideEvent;
import com.mita.schedule.domain.validation.EventValidator;
import com.mita.schedule.domain.validation.ValidationException;
import com.mita.schedule.ui.calendar.CalendarViewModel.OverrideOperationResult;
import com.mita.schedule.ui.common.TimeFormatter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

public final class OverrideEditDialogFragment extends DialogFragment {

    public static final String TAG = "OverrideEditDialogFragment";

    private static final String ARG_DATE = "date";
    private static final String ARG_OVERRIDE_ID = "override_id";
    private static final String ARG_TITLE = "title";
    private static final String ARG_START_SECONDS = "start_seconds";
    private static final String ARG_END_SECONDS = "end_seconds";
    private static final String STATE_TITLE = "state_title";
    private static final String STATE_START_SECONDS = "state_start_seconds";
    private static final String STATE_END_SECONDS = "state_end_seconds";
    private static final String STATE_TIME_PICKER_TARGET = "state_time_picker_target";
    private static final String TIME_PICKER_TAG = "override_event_time_picker";
    private static final int TARGET_NONE = 0;
    private static final int TARGET_START = 1;
    private static final int TARGET_END = 2;
    private static final LocalTime DEFAULT_START = LocalTime.of(9, 0);
    private static final LocalTime DEFAULT_END = LocalTime.of(10, 0);

    @Nullable
    private DialogEditOverrideEventBinding binding;
    @NonNull
    private LocalDate date;
    private long overrideId;
    @NonNull
    private String restoredTitle;
    @NonNull
    private LocalTime startTime;
    @NonNull
    private LocalTime endTime;
    private int timePickerTarget = TARGET_NONE;
    private boolean saving;

    @NonNull
    public static OverrideEditDialogFragment newInstance(@NonNull LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        Bundle arguments = new Bundle();
        arguments.putString(ARG_DATE, date.toString());
        arguments.putLong(ARG_OVERRIDE_ID, 0L);
        arguments.putString(ARG_TITLE, "");
        arguments.putInt(ARG_START_SECONDS, DEFAULT_START.toSecondOfDay());
        arguments.putInt(ARG_END_SECONDS, DEFAULT_END.toSecondOfDay());
        return newFragment(arguments);
    }

    @NonNull
    public static OverrideEditDialogFragment newInstance(@NonNull DateOverrideEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        Bundle arguments = new Bundle();
        arguments.putString(ARG_DATE, event.getDate().toString());
        arguments.putLong(ARG_OVERRIDE_ID, event.getId());
        arguments.putString(ARG_TITLE, event.getTitle());
        arguments.putInt(ARG_START_SECONDS, event.getStartTime().toSecondOfDay());
        arguments.putInt(ARG_END_SECONDS, event.getEndTime().toSecondOfDay());
        return newFragment(arguments);
    }

    @NonNull
    private static OverrideEditDialogFragment newFragment(@NonNull Bundle arguments) {
        OverrideEditDialogFragment fragment = new OverrideEditDialogFragment();
        fragment.setArguments(arguments);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle arguments = requireArguments();
        String dateIso = arguments.getString(ARG_DATE);
        if (dateIso == null) {
            throw new IllegalStateException("Missing required date argument");
        }
        date = LocalDate.parse(dateIso);
        overrideId = arguments.getLong(ARG_OVERRIDE_ID, 0L);
        int startSeconds = arguments.getInt(ARG_START_SECONDS, DEFAULT_START.toSecondOfDay());
        int endSeconds = arguments.getInt(ARG_END_SECONDS, DEFAULT_END.toSecondOfDay());
        String title = arguments.getString(ARG_TITLE, "");
        if (savedInstanceState != null) {
            title = savedInstanceState.getString(STATE_TITLE, title);
            startSeconds = savedInstanceState.getInt(STATE_START_SECONDS, startSeconds);
            endSeconds = savedInstanceState.getInt(STATE_END_SECONDS, endSeconds);
            timePickerTarget = savedInstanceState.getInt(STATE_TIME_PICKER_TARGET, TARGET_NONE);
        }
        restoredTitle = title == null ? "" : title;
        startTime = LocalTime.ofSecondOfDay(startSeconds);
        endTime = LocalTime.ofSecondOfDay(endSeconds);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        binding = DialogEditOverrideEventBinding.inflate(getLayoutInflater());
        binding.inputTitle.setText(restoredTitle);
        binding.inputTitle.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                hideError();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        updateTimeButtons();

        binding.buttonStartTime.setOnClickListener(v -> pickTime(TARGET_START));
        binding.buttonEndTime.setOnClickListener(v -> pickTime(TARGET_END));

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(overrideId == 0L
                        ? R.string.dialog_title_create_override
                        : R.string.dialog_title_edit_override)
                .setView(binding.getRoot())
                .setPositiveButton(R.string.action_save, null)
                .setNegativeButton(R.string.action_cancel, null);
        if (overrideId != 0L) {
            builder.setNeutralButton(R.string.action_delete, null);
        }

        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(shownDialog -> {
            Button positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positiveButton.setBackgroundResource(R.drawable.bg_dialog_primary_button);
            positiveButton.setTextColor(ContextCompat.getColorStateList(
                    requireContext(), R.color.dialog_primary_text));
            positiveButton.setOnClickListener(v -> save());
            if (overrideId != 0L) {
                Button deleteButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
                deleteButton.setOnClickListener(v -> delete());
            }
            applySavingState();
        });

        CalendarViewModel viewModel = obtainViewModel();
        viewModel.getSaving().observe(this, this::renderSaving);
        viewModel.getOverrideOperationResults().observe(this, resultEvent -> {
            if (resultEvent == null) {
                return;
            }
            OverrideOperationResult result = resultEvent.getContentIfNotHandled();
            if (result == null) {
                return;
            }
            if (result.isSuccess()) {
                dismissAllowingStateLoss();
                return;
            }
            renderSaving(false);
            showError(result.getMessageResource());
        });
        return dialog;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (timePickerTarget == TARGET_NONE) {
            return;
        }
        Fragment restoredPicker =
                getChildFragmentManager().findFragmentByTag(TIME_PICKER_TAG);
        if (restoredPicker instanceof MaterialTimePicker) {
            attachTimePickerListener((MaterialTimePicker) restoredPicker);
        } else {
            timePickerTarget = TARGET_NONE;
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        String title = binding == null ? restoredTitle : textOf(binding.inputTitle);
        outState.putString(STATE_TITLE, title);
        outState.putInt(STATE_START_SECONDS, startTime.toSecondOfDay());
        outState.putInt(STATE_END_SECONDS, endTime.toSecondOfDay());
        outState.putInt(STATE_TIME_PICKER_TARGET, timePickerTarget);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void pickTime(int target) {
        LocalTime current = target == TARGET_START ? startTime : endTime;
        int timeFormat = DateFormat.is24HourFormat(requireContext())
                ? TimeFormat.CLOCK_24H
                : TimeFormat.CLOCK_12H;
        timePickerTarget = target;
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(timeFormat)
                .setHour(current.getHour())
                .setMinute(current.getMinute())
                .setTitleText(target == TARGET_START
                        ? R.string.label_start_time
                        : R.string.label_end_time)
                .build();
        attachTimePickerListener(picker);
        picker.show(getChildFragmentManager(), TIME_PICKER_TAG);
    }

    private void attachTimePickerListener(@NonNull MaterialTimePicker picker) {
        int target = timePickerTarget;
        picker.clearOnPositiveButtonClickListeners();
        picker.clearOnNegativeButtonClickListeners();
        picker.clearOnCancelListeners();
        picker.addOnPositiveButtonClickListener(dialog -> {
            LocalTime picked = LocalTime.of(picker.getHour(), picker.getMinute());
            if (target == TARGET_START) {
                startTime = picked;
            } else if (target == TARGET_END) {
                endTime = picked;
            }
            timePickerTarget = TARGET_NONE;
            updateTimeButtons();
        });
        picker.addOnNegativeButtonClickListener(v -> timePickerTarget = TARGET_NONE);
        picker.addOnCancelListener(dialog -> timePickerTarget = TARGET_NONE);
    }

    private void updateTimeButtons() {
        if (binding == null) {
            return;
        }
        binding.buttonStartTime.setText(getString(R.string.time_button_label,
                getString(R.string.label_start_time), TimeFormatter.format(startTime)));
        binding.buttonEndTime.setText(getString(R.string.time_button_label,
                getString(R.string.label_end_time), TimeFormatter.format(endTime)));
        hideError();
    }

    private void save() {
        if (binding == null || saving) {
            return;
        }
        String title = textOf(binding.inputTitle);
        try {
            EventValidator.requireValidTitle(title);
            EventValidator.requireValidTimeRange(startTime, endTime);
        } catch (ValidationException exception) {
            showError(CalendarViewModel.messageResourceFor(exception.getReason()));
            return;
        }

        renderSaving(true);
        CalendarViewModel viewModel = obtainViewModel();
        if (overrideId == 0L) {
            viewModel.createOverride(date, title, startTime, endTime);
        } else {
            viewModel.updateOverride(overrideId, date, title, startTime, endTime);
        }
    }

    private void delete() {
        if (saving) {
            return;
        }
        obtainViewModel().deleteOverride(overrideId);
        dismissAllowingStateLoss();
    }

    private void renderSaving(@Nullable Boolean savingValue) {
        saving = Boolean.TRUE.equals(savingValue);
        if (binding != null) {
            binding.progressSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
        }
        applySavingState();
    }

    private void applySavingState() {
        Dialog dialog = getDialog();
        if (!(dialog instanceof AlertDialog)) {
            return;
        }
        AlertDialog alertDialog = (AlertDialog) dialog;
        setButtonEnabled(alertDialog.getButton(AlertDialog.BUTTON_POSITIVE), !saving);
        setButtonEnabled(alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE), !saving);
        if (overrideId != 0L) {
            setButtonEnabled(alertDialog.getButton(AlertDialog.BUTTON_NEUTRAL), !saving);
        }
        setCancelable(!saving);
    }

    private static void setButtonEnabled(@Nullable Button button, boolean enabled) {
        if (button != null) {
            button.setEnabled(enabled);
        }
    }

    private void showError(@StringRes int messageResource) {
        if (binding == null) {
            return;
        }
        binding.textError.setText(messageResource);
        binding.textError.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        if (binding != null) {
            binding.textError.setVisibility(View.GONE);
        }
    }

    @NonNull
    private CalendarViewModel obtainViewModel() {
        MainActivity activity = (MainActivity) requireActivity();
        return new ViewModelProvider(requireParentFragment(), activity.getViewModelFactory())
                .get(CalendarViewModel.class);
    }

    @NonNull
    private static String textOf(@NonNull EditText editText) {
        CharSequence text = editText.getText();
        return text == null ? "" : text.toString();
    }
}
