package com.example.playon.data;

import androidx.annotation.Nullable;

import com.example.playon.data.ors.OrsResponse;

import retrofit2.Call;

/**
 * Permintaan rute ORS yang sedang berjalan. Satu permintaan bisa terdiri dari beberapa request
 * (koreksi panjang, ulang tanpa bahasa), jadi pembatalan lewat objek ini, bukan lewat Call.
 */
public class RouteRequest {

    @Nullable private Call<OrsResponse> current;
    private boolean cancelled;
    /** Callback untuk hasil tiap request (dipakai ulang saat percobaan ulang). */
    Callback<RouteResult> attemptCallback;

    synchronized void setCurrent(@Nullable Call<OrsResponse> call) {
        current = call;
        if (cancelled && call != null) {
            call.cancel();
        }
    }

    public synchronized boolean isCancelled() {
        return cancelled;
    }

    public synchronized void cancel() {
        cancelled = true;
        if (current != null) {
            current.cancel();
        }
    }
}
