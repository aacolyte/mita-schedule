package com.mita.schedule;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.mita.schedule.databinding.ActivityMainBinding;
import com.mita.schedule.ui.common.NotificationPermissionCoordinator;
import com.mita.schedule.ui.daily.DailyScheduleFragment;

public class MainActivity extends AppCompatActivity {

    private final NotificationPermissionCoordinator notificationPermissionCoordinator =
            new NotificationPermissionCoordinator(this, this::onNotificationPermissionDenied);

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        binding.bottomNav.setOnItemSelectedListener(item -> {
            if (item.getItemId() != R.id.nav_daily) {
                return false;
            }
            showDailySchedule();
            return true;
        });
        showDailySchedule();

        if (savedInstanceState == null) {
            notificationPermissionCoordinator.requestIfNeeded(this);
        }
    }

    @NonNull
    public ViewModelProvider.Factory getViewModelFactory() {
        MitaScheduleApplication application = (MitaScheduleApplication) getApplication();
        return application.getContainer().getViewModelFactory();
    }

    private void showDailySchedule() {
        FragmentManager fragmentManager = getSupportFragmentManager();
        if (fragmentManager.findFragmentById(R.id.fragment_container) != null) {
            return;
        }
        fragmentManager.beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.fragment_container, new DailyScheduleFragment(),
                        DailyScheduleFragment.TAG)
                .commit();
    }

    private void onNotificationPermissionDenied() {
        Snackbar.make(binding.getRoot(), R.string.notification_permission_denied,
                        Snackbar.LENGTH_LONG)
                .setAnchorView(binding.bottomNav)
                .setAction(R.string.action_settings,
                        v -> NotificationPermissionCoordinator.openNotificationSettings(this))
                .show();
    }
}
