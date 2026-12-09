package com.example.playon.domain;

import java.util.Locale;

/** Format angka lari untuk tampilan, dengan koma desimal ala Indonesia. */
public final class RunFormat {

    private RunFormat() {
    }

    /** Durasi: "4:05" di bawah satu jam, "1:02:03" kalau lebih. */
    public static String duration(long totalSeconds) {
        long s = Math.max(0, totalSeconds);
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long sec = s % 60;
        if (h > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", h, m, sec);
        }
        return String.format(Locale.US, "%d:%02d", m, sec);
    }

    /**
     * Jarak dalam km dengan dua desimal, dibulatkan ke bawah supaya "1,00" baru muncul setelah
     * benar-benar 1 km. Contoh 2457 m → "2,45".
     */
    public static String km(double meters) {
        if (Double.isNaN(meters) || meters < 0) {
            meters = 0;
        }
        long hundredths = (long) Math.floor(meters / 10.0 + 1e-9);
        return String.format(Locale.US, "%d,%02d", hundredths / 100, hundredths % 100);
    }

    /** Ketinggian dalam meter tanpa desimal, contoh 12,6 → "13". */
    public static String meters(double meters) {
        if (Double.isNaN(meters)) {
            return "0";
        }
        return String.valueOf(Math.round(meters));
    }
}
