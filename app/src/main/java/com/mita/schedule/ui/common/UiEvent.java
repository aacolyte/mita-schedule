package com.mita.schedule.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

public final class UiEvent<T> {

    private final T content;
    private boolean handled;

    public UiEvent(@NonNull T content) {
        this.content = Objects.requireNonNull(content, "content must not be null");
    }

    @Nullable
    public T getContentIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    @NonNull
    public T peekContent() {
        return content;
    }
}
