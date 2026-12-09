package com.example.playon.domain;

/**
 * Batas panjang lari (keputusan 9 Desember).
 * <ul>
 *   <li>Disimpan: minimal 250 m <b>dan</b> 5 menit. Di bawah itu dianggap tidak sengaja / tes,
 *       jadi hanya bisa dibuang supaya Activities dan statistik tidak berisi sesi sampah.</li>
 *   <li>Masuk streak: ≥ 1 km <b>atau</b> ≥ 10 menit ({@link StreakCalculator#isRunDay}).</li>
 * </ul>
 */
public final class RunLength {

    public static final double MIN_SAVE_DIST_M = 250;
    public static final long MIN_SAVE_DURATION_S = 5 * 60;

    private RunLength() {
    }

    /** True kalau lari cukup panjang untuk disimpan. */
    public static boolean canSave(double distanceM, long durationS) {
        return distanceM >= MIN_SAVE_DIST_M && durationS >= MIN_SAVE_DURATION_S;
    }

    /** True kalau lari ini membuat harinya dihitung sebagai hari lari di streak. */
    public static boolean countsForStreak(double distanceM, long durationS) {
        return StreakCalculator.isRunDay(distanceM, durationS);
    }
}
