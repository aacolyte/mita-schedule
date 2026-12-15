package com.mita.schedule.ui.daily;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.mita.schedule.MainActivity;
import com.mita.schedule.databinding.FragmentDailyScheduleBinding;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.ui.common.ExactAlarmPermissionPrompter;

import java.util.List;

public final class DailyScheduleFragment extends Fragment {

    public static final String TAG = "DailyScheduleFragment";

    @Nullable
    private FragmentDailyScheduleBinding binding;
    private DailyScheduleViewModel viewModel;
    private DailyEventAdapter adapter;
    @Nullable
    private Snackbar exactAlarmSnackbar;
    private boolean loading = true;
    private boolean hasEvents;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MainActivity activity = (MainActivity) requireActivity();
        viewModel = new ViewModelProvider(this, activity.getViewModelFactory())
                .get(DailyScheduleViewModel.class);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDailyScheduleBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        adapter = new DailyEventAdapter(new DailyEventAdapter.Listener() {
            @Override
            public void onEventClicked(@NonNull DailyEvent event) {
                showEditDialog(event);
            }

            @Override
            public void onEnabledChanged(@NonNull DailyEvent event, boolean enabled) {
                viewModel.setEventEnabled(event.getId(), enabled);
            }
        });
        binding.recyclerDaily.setAdapter(adapter);
        binding.fabAddDaily.setOnClickListener(v -> showEditDialog(null));

        viewModel.getEvents().observe(getViewLifecycleOwner(), this::renderEvents);
        viewModel.getLoading().observe(getViewLifecycleOwner(), this::renderLoading);
        viewModel.getMessages().observe(getViewLifecycleOwner(), messageEvent -> {
            Integer messageResource = messageEvent.getContentIfNotHandled();
            FragmentDailyScheduleBinding localBinding = binding;
            if (messageResource != null && localBinding != null) {
                Snackbar.make(localBinding.getRoot(), messageResource, Snackbar.LENGTH_LONG)
                        .show();
            }
        });

    }

    @Override
    public void onResume() {
        super.onResume();
        promptExactAlarmPermissionIfNeeded();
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
        FragmentDailyScheduleBinding localBinding = binding;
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

    private void renderEvents(@Nullable List<DailyEvent> events) {
        if (adapter != null) {
            adapter.submitList(events);
        }
        hasEvents = events != null && !events.isEmpty();
        updateContentVisibility();
    }

    private void renderLoading(@Nullable Boolean isLoading) {
        loading = Boolean.TRUE.equals(isLoading);
        updateContentVisibility();
    }

    private void updateContentVisibility() {
        FragmentDailyScheduleBinding localBinding = binding;
        if (localBinding == null) {
            return;
        }
        localBinding.progressLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        localBinding.recyclerDaily.setVisibility(
                !loading && hasEvents ? View.VISIBLE : View.GONE);
        localBinding.emptyView.setVisibility(
                !loading && !hasEvents ? View.VISIBLE : View.GONE);
    }

    private void showEditDialog(@Nullable DailyEvent event) {
        DailyEventEditDialogFragment.newInstance(event)
                .show(getChildFragmentManager(), DailyEventEditDialogFragment.TAG);
    }

    @Override
    public void onDestroyView() {
        dismissExactAlarmSnackbar();
        FragmentDailyScheduleBinding localBinding = binding;
        if (localBinding != null) {
            localBinding.recyclerDaily.setAdapter(null);
        }
        binding = null;
        adapter = null;
        super.onDestroyView();
    }
}
