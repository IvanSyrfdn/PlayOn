package com.example.playon.ui.common;

import androidx.annotation.Nullable;

/** Nilai LiveData sekali pakai (misalnya hasil login), supaya tidak diproses ulang saat layar dibuat ulang. */
public class Event<T> {

    private final T content;
    private boolean handled;

    public Event(T content) {
        this.content = content;
    }

    @Nullable
    public T consume() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }
}
