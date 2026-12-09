package com.example.playon.domain;

/**
 * Koreksi panjang rute ORS (plan master bagian 10): kalau selisih rute dengan target lebih dari
 * 15%, minta ulang dengan panjang yang dikoreksi, maksimal 3 kali. Rute yang paling dekat dengan
 * target yang dipakai.
 */
public final class RouteLengthCorrector {

    public static final double TOLERANCE = 0.15;
    public static final int MAX_RETRIES = 3;
    /** Batas faktor koreksi per langkah, supaya satu hasil aneh tidak membuat permintaan ekstrem. */
    private static final double MIN_FACTOR = 0.5;
    private static final double MAX_FACTOR = 2.0;

    private final double targetM;
    private double requestM;
    private int retries;
    private double bestDiff = Double.POSITIVE_INFINITY;
    private int bestAttempt = -1;
    private int attempt = -1;

    public RouteLengthCorrector(double targetM) {
        this.targetM = targetM;
        this.requestM = targetM;
    }

    /** Panjang yang diminta ke ORS untuk percobaan berikutnya. */
    public double requestM() {
        return requestM;
    }

    public static boolean withinTolerance(double targetM, double actualM) {
        return targetM > 0 && Math.abs(actualM - targetM) / targetM <= TOLERANCE;
    }

    /**
     * Catat hasil percobaan.
     *
     * @return true kalau perlu minta ulang (panjang baru ada di {@link #requestM()})
     */
    public boolean onResult(double actualM) {
        attempt++;
        double diff = Math.abs(actualM - targetM);
        if (diff < bestDiff) {
            bestDiff = diff;
            bestAttempt = attempt;
        }
        if (withinTolerance(targetM, actualM) || retries >= MAX_RETRIES || actualM <= 0) {
            return false;
        }
        double factor = targetM / actualM;
        factor = Math.max(MIN_FACTOR, Math.min(MAX_FACTOR, factor));
        requestM = requestM * factor;
        retries++;
        return true;
    }

    /** Indeks percobaan (0 = pertama) yang hasilnya paling dekat dengan target. */
    public int bestAttempt() {
        return bestAttempt;
    }

    public int retries() {
        return retries;
    }
}
