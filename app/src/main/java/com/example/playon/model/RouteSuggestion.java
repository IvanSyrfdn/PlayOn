package com.example.playon.model;

/**
 * Satu kartu saran rute (plan master bagian 10): rute favorit, jaga streak, atau naik level.
 * Rute boleh null selama rute loop baru belum dibuat (misalnya lokasi belum ketemu).
 */
public class RouteSuggestion {

    public enum Kind {
        /** Rute yang paling sering dipakai. */
        FAVORITE,
        /** Sekitar 70% rata-rata jarak, minimal 1,5 km. */
        KEEP_STREAK,
        /** Sekitar 120% rata-rata jarak. */
        LEVEL_UP
    }

    public Kind kind;
    /** Null kalau rute loop belum dibuat. */
    public Route route;
    /** Target jarak (meter): panjang rute favorit, atau target saran. */
    public double targetDistM;
    /** Estimasi waktu dari pace rata-rata pengguna (detik). */
    public int estimatedTimeS;
    /** Berapa kali rute favorit dipakai. */
    public int uses;
    /** Rute loop sedang dibuat. */
    public boolean loading;

    /** Panjang yang ditampilkan: panjang rute asli kalau sudah ada. */
    public double distanceM() {
        return route != null && route.distanceM > 0 ? route.distanceM : targetDistM;
    }
}
