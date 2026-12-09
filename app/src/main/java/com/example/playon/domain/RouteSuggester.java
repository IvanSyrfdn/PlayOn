package com.example.playon.domain;

import java.util.List;

/**
 * Target jarak untuk saran rute (plan master bagian 10): "Jaga streak" sekitar 70% dari
 * rata-rata jarak (minimal 1,5 km) dan "Naik level" sekitar 120%. "Rute favorit" diambil dari
 * database, bukan dihitung di sini.
 */
public final class RouteSuggester {

    /** Rata-rata dihitung dari lari terbaru sebanyak ini. */
    public static final int RECENT_RUNS = 10;
    /** Lari lebih pendek dari ini tidak ikut rata-rata (uji coba, salah tekan). */
    public static final double MIN_RUN_M = 500;
    /** Rata-rata acuan kalau belum ada riwayat. */
    public static final double DEFAULT_AVG_M = 3000;
    public static final double KEEP_STREAK_RATIO = 0.7;
    public static final double KEEP_STREAK_MIN_M = 1500;
    public static final double LEVEL_UP_RATIO = 1.2;

    private RouteSuggester() {
    }

    /**
     * Rata-rata jarak lari terbaru.
     *
     * @param distancesNewestFirst jarak lari selesai, terbaru dulu
     */
    public static double averageM(List<Double> distancesNewestFirst) {
        double sum = 0;
        int n = 0;
        if (distancesNewestFirst != null) {
            for (Double d : distancesNewestFirst) {
                if (d == null || d < MIN_RUN_M) {
                    continue;
                }
                sum += d;
                n++;
                if (n == RECENT_RUNS) {
                    break;
                }
            }
        }
        return n == 0 ? DEFAULT_AVG_M : sum / n;
    }

    public static double keepStreakM(double averageM) {
        return clampRound(Math.max(KEEP_STREAK_MIN_M, averageM * KEEP_STREAK_RATIO));
    }

    public static double levelUpM(double averageM) {
        double level = clampRound(averageM * LEVEL_UP_RATIO);
        // Pastikan "Naik level" memang lebih jauh dari "Jaga streak".
        double streak = keepStreakM(averageM);
        return level <= streak ? clampRound(streak + 500) : level;
    }

    /** Rute "Naik level" minimal sepanjang ini dibanding rute "Jaga streak". */
    public static final double LEVEL_UP_MIN_RATIO = 1.1;

    /**
     * True kalau rute "Naik level" memang lebih jauh dari rute "Jaga streak". Panjang rute ORS bisa
     * meleset dari target, jadi yang dibandingkan panjang rute aslinya.
     */
    public static boolean levelUpIsLonger(double keepStreakRouteM, double levelUpRouteM) {
        return levelUpRouteM >= keepStreakRouteM * LEVEL_UP_MIN_RATIO;
    }

    /** Estimasi waktu (detik) untuk jarak dengan pace tertentu. */
    public static int estimateTimeS(double distM, double paceSecPerKm) {
        double pace = paceSecPerKm > 0 && !Double.isNaN(paceSecPerKm) ? paceSecPerKm
                : RuleBasedCoach.DEFAULT_PACE_SEC_PER_KM;
        return (int) Math.round(distM / 1000.0 * pace);
    }

    /** Bulatkan ke 100 m dan jaga dalam batas validasi jarak. */
    static double clampRound(double m) {
        double r = Math.round(m / 100.0) * 100.0;
        return Math.max(RunValidator.MIN_DIST_M, Math.min(RunValidator.MAX_DIST_M, r));
    }
}
