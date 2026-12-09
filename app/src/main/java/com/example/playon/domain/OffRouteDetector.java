package com.example.playon.domain;

/**
 * Deteksi keluar rute (plan master bagian 10): peringatan kalau jarak ke garis rute &gt; 40 m
 * selama 10 detik, dianggap kembali kalau &lt; 25 m, dan peringatan diulang paling cepat tiap
 * 30 detik selama masih di luar rute.
 */
public final class OffRouteDetector {

    public static final double OFF_DISTANCE_M = 40;
    public static final double BACK_DISTANCE_M = 25;
    public static final long OFF_DELAY_MS = 10_000;
    public static final long REPEAT_MS = 30_000;

    public enum Event { NONE, LEFT_ROUTE, STILL_OFF, BACK_ON_ROUTE }

    private boolean off;
    private long farSinceMs = -1;
    private long lastAlertMs;

    public boolean isOffRoute() {
        return off;
    }

    /** Dipanggil untuk setiap posisi baru selama lari berjalan (bukan saat pause). */
    public Event update(double distanceToRouteM, long nowMs) {
        if (Double.isNaN(distanceToRouteM)) {
            return Event.NONE;
        }
        if (!off) {
            if (distanceToRouteM > OFF_DISTANCE_M) {
                if (farSinceMs < 0) {
                    farSinceMs = nowMs;
                }
                if (nowMs - farSinceMs >= OFF_DELAY_MS) {
                    off = true;
                    lastAlertMs = nowMs;
                    return Event.LEFT_ROUTE;
                }
            } else {
                farSinceMs = -1;
            }
            return Event.NONE;
        }
        if (distanceToRouteM < BACK_DISTANCE_M) {
            off = false;
            farSinceMs = -1;
            return Event.BACK_ON_ROUTE;
        }
        if (nowMs - lastAlertMs >= REPEAT_MS) {
            lastAlertMs = nowMs;
            return Event.STILL_OFF;
        }
        return Event.NONE;
    }

    /** Pause: hitungan 10 detik dimulai ulang setelah lanjut. Status keluar rute tetap. */
    public void onPause() {
        farSinceMs = -1;
    }
}
