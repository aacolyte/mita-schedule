package com.mita.schedule;

import android.app.Application;

import androidx.annotation.NonNull;

import com.mita.schedule.data.notification.NotificationChannels;
import com.mita.schedule.di.AppContainer;

public final class MitaScheduleApplication extends Application {

    private AppContainer container;

    @Override
    public void onCreate() {
        super.onCreate();
        container = new AppContainer(this);
        NotificationChannels.create(this);
        container.getScheduleRefresher().refreshAsync();
    }

    @NonNull
    public AppContainer getContainer() {
        AppContainer local = container;
        if (local == null) {
            throw new IllegalStateException("AppContainer has not been initialized");
        }
        return local;
    }
}
