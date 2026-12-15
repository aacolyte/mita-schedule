package com.mita.schedule.domain.common;

import androidx.annotation.NonNull;

public interface DataListener<T> {

    void onData(@NonNull T value);
}
