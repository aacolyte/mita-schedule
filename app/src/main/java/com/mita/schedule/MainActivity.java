package com.mita.schedule;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.mita.schedule.databinding.ActivityMainBinding;
import com.mita.schedule.di.AppContainer;
import com.mita.schedule.domain.scheduler.AlarmScheduler;
import com.mita.schedule.ui.calendar.CalendarFragment;
import com.mita.schedule.ui.common.NotificationPermissionCoordinator;
import com.mita.schedule.ui.common.ScaledTileBackgroundDrawable;
import com.mita.schedule.ui.daily.DailyScheduleFragment;

public class MainActivity extends AppCompatActivity {

    private final NotificationPermissionCoordinator notificationPermissionCoordinator =
            new NotificationPermissionCoordinator(this, this::onNotificationPermissionDenied);

    private ActivityMainBinding binding;

    @Nullable
    private ScaledTileBackgroundDrawable tileBackground;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        tileBackground = new ScaledTileBackgroundDrawable(
                getResources(), R.drawable.bg_anime_doodle_tile);
        binding.fragmentContainer.setBackground(tileBackground);
        final int navBasePaddingLeft = binding.bottomNav.getPaddingLeft();
        final int navBasePaddingTop = binding.bottomNav.getPaddingTop();
        final int navBasePaddingRight = binding.bottomNav.getPaddingRight();
        final int navBasePaddingBottom = binding.bottomNav.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            binding.bottomNav.setPadding(navBasePaddingLeft, navBasePaddingTop,
                    navBasePaddingRight, navBasePaddingBottom + systemBars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        binding.bottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_daily) {
                showDailySchedule();
                return true;
            }
            if (itemId == R.id.nav_calendar) {
                showCalendar();
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            showDailySchedule();
            notificationPermissionCoordinator.requestIfNeeded(this);
        } else {
            Fragment visible = findVisibleFragment();
            if (visible instanceof CalendarFragment) {
                binding.bottomNav.setSelectedItemId(R.id.nav_calendar);
            } else if (visible == null) {
                showDailySchedule();
            } else {
                binding.bottomNav.setSelectedItemId(R.id.nav_daily);
            }
        }
    }

    @NonNull
    public ViewModelProvider.Factory getViewModelFactory() {
        return getContainer().getViewModelFactory();
    }

    @NonNull
    public AlarmScheduler getAlarmScheduler() {
        return getContainer().getAlarmScheduler();
    }

    /**
     * Drives the shared doodle background's vertical parallax (Daily list
     * scrolling). Safe to call after {@code onCreate} wiring; a no-op before
     * the background exists. Main thread only, like the scroll callbacks
     * that invoke it.
     */
    @MainThread
    public void setTileBackgroundParallaxOffset(float offsetPx) {
        ScaledTileBackgroundDrawable background = tileBackground;
        if (background != null) {
            background.setVerticalParallaxOffset(offsetPx);
        }
    }

    @NonNull
    private AppContainer getContainer() {
        MitaScheduleApplication application = (MitaScheduleApplication) getApplication();
        return application.getContainer();
    }

    private void showDailySchedule() {
        showFragment(DailyScheduleFragment.TAG, new DailyScheduleFragment());
    }

    private void showCalendar() {
        showFragment(CalendarFragment.TAG, new CalendarFragment());
    }

    private void showFragment(@NonNull String tag, @NonNull Fragment newFragment) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        Fragment target = fragmentManager.findFragmentByTag(tag);
        FragmentTransaction transaction =
                fragmentManager.beginTransaction().setReorderingAllowed(true);
        if (target == null) {
            target = newFragment;
            transaction.add(R.id.fragment_container, target, tag);
        }
        for (Fragment fragment : fragmentManager.getFragments()) {
            if (fragment != null && fragment != target && !fragment.isHidden()) {
                transaction.hide(fragment);
            }
        }
        if (target.isHidden()) {
            transaction.show(target);
        }
        if (!transaction.isEmpty()) {
            transaction.commitNow();
        }
    }

    @Nullable
    private Fragment findVisibleFragment() {
        for (Fragment fragment : getSupportFragmentManager().getFragments()) {
            if (fragment != null && fragment.isAdded() && !fragment.isHidden()) {
                return fragment;
            }
        }
        return null;
    }

    private void onNotificationPermissionDenied() {
        ActivityMainBinding localBinding = binding;
        if (localBinding == null) {
            return;
        }
        Snackbar.make(localBinding.getRoot(), R.string.notification_permission_denied,
                        Snackbar.LENGTH_LONG)
                .setAnchorView(localBinding.bottomNav)
                .setAction(R.string.action_settings,
                        v -> NotificationPermissionCoordinator.openNotificationSettings(this))
                .show();
    }
}
