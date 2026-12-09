package com.example.playon.data;

import androidx.annotation.Nullable;

import com.example.playon.model.Route;

/** Hasil membuat rute: rute, atau jenis kegagalan untuk pesan ke pengguna. */
public final class RouteResult {

    public enum Error {
        /** ORS_KEY belum diisi di local.properties. */
        NO_KEY,
        /** Tidak ada internet atau server tidak menjawab. */
        OFFLINE,
        /** ORS 403: kuota harian habis atau akses ditolak. */
        QUOTA,
        /** ORS 429: terlalu banyak request per menit. */
        RATE_LIMIT,
        /** ORS tidak menemukan jalan di sekitar titik mulai. */
        NOT_FOUND,
        /** Kegagalan lain. */
        FAILED
    }

    @Nullable public final Route route;
    @Nullable public final Error error;

    private RouteResult(@Nullable Route route, @Nullable Error error) {
        this.route = route;
        this.error = error;
    }

    public static RouteResult ok(Route route) {
        return new RouteResult(route, null);
    }

    public static RouteResult fail(Error error) {
        return new RouteResult(null, error);
    }

    public boolean isOk() {
        return route != null;
    }
}
