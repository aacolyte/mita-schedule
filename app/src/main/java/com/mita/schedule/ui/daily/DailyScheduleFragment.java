package com.mita.schedule.ui.daily;

import android.graphics.Outline;
import android.graphics.Rect;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.ViewOutlineProvider;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.snackbar.Snackbar;
import com.mita.schedule.MainActivity;
import com.mita.schedule.R;
import com.mita.schedule.databinding.FragmentDailyScheduleBinding;
import com.mita.schedule.domain.model.DailyEvent;
import com.mita.schedule.ui.common.ExactAlarmPermissionPrompter;

import java.util.List;

public final class DailyScheduleFragment extends Fragment {

    public static final String TAG = "DailyScheduleFragment";

    private static final float SCROLL_EPSILON_PX = 0.5f;

    @Nullable
    private FragmentDailyScheduleBinding binding;
    private DailyScheduleViewModel viewModel;
    private DailyEventAdapter adapter;
    @Nullable
    private Snackbar exactAlarmSnackbar;
    private boolean loading = true;
    private boolean hasEvents;
    private int headerCollapseDistancePx;
    private int subtitleFadeDistancePx;
    private int recyclerCollapseTravelPx;
    private int lastAppliedScrollPx = Integer.MIN_VALUE;

    // Allocation-free per scroll event: primitive math only, no Bitmap or
    // object creation inside onScrolled.
    private final RecyclerView.OnScrollListener dailyScrollListener =
            new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    applyScrollEffects(false);
                }
            };

    // Re-apply after layout so restored scroll position / size changes are
    // reflected without relying on a scroll delta.
    private final ViewTreeObserver.OnGlobalLayoutListener dailyGlobalLayoutListener =
            () -> applyScrollEffects(false);

    @Nullable
    private ViewTreeObserver liveLayoutObserver;

    // The global-layout listener must be registered on the window observer
    // captured at attach time and removed from that same instance on
    // detach: resolving getViewTreeObserver() at removal time (in
    // onDestroyView the view is already detached) would yield a fresh
    // empty floating observer and silently fail to unregister.
    private final View.OnAttachStateChangeListener dailyAttachStateListener =
            new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View view) {
                    registerDailyGlobalLayoutListener(view.getViewTreeObserver());
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View view) {
                    unregisterDailyGlobalLayoutListener();
                }
            };

    private void registerDailyGlobalLayoutListener(@NonNull ViewTreeObserver observer) {
        if (liveLayoutObserver != null) {
            return;
        }
        liveLayoutObserver = observer;
        observer.addOnGlobalLayoutListener(dailyGlobalLayoutListener);
    }

    private void unregisterDailyGlobalLayoutListener() {
        ViewTreeObserver observer = liveLayoutObserver;
        if (observer != null) {
            observer.removeOnGlobalLayoutListener(dailyGlobalLayoutListener);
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
        headerCollapseDistancePx = dpToPx(DailyScrollEffects.COLLAPSE_DISTANCE_DP);
        subtitleFadeDistancePx = dpToPx(DailyScrollEffects.SUBTITLE_FADE_DISTANCE_DP);
        recyclerCollapseTravelPx = dpToPx(24f);
        binding.recyclerDaily.addOnScrollListener(dailyScrollListener);
        applyListCornerRadius(binding.recyclerDaily);
        View root = binding.getRoot();
        root.addOnAttachStateChangeListener(dailyAttachStateListener);
        if (root.isAttachedToWindow()) {
            registerDailyGlobalLayoutListener(root.getViewTreeObserver());
        }
        applyScrollEffects(true);
        binding.fabAddDaily.setOnClickListener(v -> showEditDialog(null));

        viewModel.getEvents().observe(getViewLifecycleOwner(), this::renderEvents);
        viewModel.getHeaderState().observe(getViewLifecycleOwner(), this::renderHeader);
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
        viewModel.refreshHeaderState();
        promptExactAlarmPermissionIfNeeded();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden) {
            dismissExactAlarmSnackbar();
            applyBackgroundParallax(DailyScrollEffects.backgroundOffsetForScroll(0));
        } else {
            viewModel.refreshHeaderState();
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

    private void applyScrollEffects(boolean force) {
        FragmentDailyScheduleBinding localBinding = binding;
        if (localBinding == null) {
            return;
        }
        int scrollPx = resolveScrollPx(localBinding.recyclerDaily);
        if (!force && Math.abs(scrollPx - lastAppliedScrollPx) < SCROLL_EPSILON_PX) {
            return;
        }
        lastAppliedScrollPx = scrollPx;

        float collapseProgress = DailyScrollEffects.progressForScroll(scrollPx, headerCollapseDistancePx);
        float subtitleProgress = DailyScrollEffects.subtitleProgressForScroll(
                scrollPx, subtitleFadeDistancePx);

        View titleRow = localBinding.headerDailyTitleRow;
        float titleScale = DailyScrollEffects.titleScaleForScroll(scrollPx, headerCollapseDistancePx);
        titleRow.setScaleX(titleScale);
        titleRow.setScaleY(titleScale);
        titleRow.setTranslationY(DailyScrollEffects.titleTranslationForScroll(scrollPx, headerCollapseDistancePx));

        View subtitle = localBinding.textDailySubtitle;
        float subtitleAlpha = clamp01(1f - subtitleProgress);
        subtitle.setAlpha(subtitleAlpha);
        subtitle.setTranslationY(DailyScrollEffects.subtitleTranslationForScroll(
                scrollPx, subtitleFadeDistancePx));

        // GPU-only collapse: translate the fixed list container upward instead of
        // mutating margins/padding. This avoids layout thrash and feedback loops
        // while the user holds or micro-drags at the same offset.
        float listTranslation = -collapseProgress * recyclerCollapseTravelPx;
        localBinding.recyclerDaily.setTranslationY(listTranslation);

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

    private void renderHeader(@Nullable DailyScheduleViewModel.HeaderState state) {
        FragmentDailyScheduleBinding localBinding = binding;
        if (localBinding == null || state == null) {
            return;
        }
        String dateText = DailyHeaderFormatter.formatDate(state.getDate());
        int activeTaskCount = state.getActiveTaskCount();
        String activeTasks = getResources().getQuantityString(
                R.plurals.daily_header_active_tasks, activeTaskCount, activeTaskCount);
        localBinding.textDailySubtitle.setText(
                getString(R.string.daily_header_subtitle, dateText, activeTasks));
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
        if (!loading && !hasEvents) {
            lastAppliedScrollPx = Integer.MIN_VALUE;
            applyScrollEffects(true);
        }
    }

    private void showEditDialog(@Nullable DailyEvent event) {
        DailyEventEditDialogFragment.newInstance(event)
                .show(getChildFragmentManager(), DailyEventEditDialogFragment.TAG);
    }

    private int dpToPx(float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    @Override
    public void onDestroyView() {
        dismissExactAlarmSnackbar();
        FragmentDailyScheduleBinding localBinding = binding;
        if (localBinding != null) {
            unregisterDailyGlobalLayoutListener();
            localBinding.getRoot().removeOnAttachStateChangeListener(
                    dailyAttachStateListener);
            localBinding.recyclerDaily.removeOnScrollListener(dailyScrollListener);
            localBinding.recyclerDaily.setAdapter(null);
        }
        applyBackgroundParallax(DailyScrollEffects.backgroundOffsetForScroll(0));
        lastAppliedScrollPx = Integer.MIN_VALUE;
        binding = null;
        adapter = null;
        super.onDestroyView();
    }
}