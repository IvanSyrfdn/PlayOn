package com.example.playon.domain;

import java.util.Locale;

/** Perhitungan pace. Semua pace dalam detik per km. */
public final class PaceCalculator {

    private PaceCalculator() {
    }

    /** Target pace dari jarak (meter) dan waktu (detik). NaN kalau jarak atau waktu tidak positif. */
    public static double targetPaceSecPerKm(double distM, int timeS) {
        if (distM <= 0 || timeS <= 0) {
            return Double.NaN;
        }
        return timeS / (distM / 1000.0);
    }

    /** Format pace ke "m:ss", contoh 360 → "6:00". Pace tidak valid ditampilkan "--:--". */
    public static String format(double secPerKm) {
        if (Double.isNaN(secPerKm) || Double.isInfinite(secPerKm) || secPerKm < 0) {
            return "--:--";
        }
        long total = Math.round(secPerKm);  // bulatkan dulu supaya tidak muncul "5:60"
        return String.format(Locale.US, "%d:%02d", total / 60, total % 60);
    }
}
