package com.example.playon.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Koreksi panjang rute ORS (plan master bagian 10): kalau selisih rute dengan target lebih dari
 * 15%, minta ulang dengan panjang yang dikoreksi, maksimal 3 kali per seed. Rute yang paling dekat
 * dengan target yang dipakai.
 *
 * <p>Panjang hasil {@code round_trip} ORS tidak sebanding lurus dengan panjang yang diminta
 * (di ITS, target 3,6 km menghasilkan 7,1 / 2,3 / 5,0 / 2,4 km), jadi:
 * <ul>
 *   <li>Begitu ada hasil yang kepanjangan dan yang kependekan, permintaan berikutnya diambil di
 *   antara keduanya (interpolasi), bukan dikali terus sehingga berayun.</li>
 *   <li>Kalau setelah 3 kali ulang masih meleset, dicoba seed lain ({@link #MAX_SEEDS}) mulai dari
 *   perkiraan terbaik sejauh ini. Bentuk loop seed lain bisa jauh lebih pas.</li>
 * </ul>
 */
public final class RouteLengthCorrector {

    public static final double TOLERANCE = 0.15;
    /** Ulang maksimal per seed. */
    public static final int MAX_RETRIES = 3;
    /** Jumlah seed yang dicoba (seed awal + seed lain). */
    public static final int MAX_SEEDS = 2;
    /** Batas faktor koreksi per langkah, supaya satu hasil aneh tidak membuat permintaan ekstrem. */
    private static final double MIN_FACTOR = 0.5;
    private static final double MAX_FACTOR = 2.0;
    /** Permintaan yang selisihnya di bawah ini dianggap sama. */
    private static final double SAME_REQUEST = 0.02;

    private final double targetM;
    private double requestM;
    private int retries;
    private int seeds = 1;
    private boolean changeSeed;
    private double bestDiff = Double.POSITIVE_INFINITY;
    private double bestRequestM;
    private double bestActualM;
    private int bestAttempt = -1;
    private int attempt = -1;
    /** Pasangan {diminta, didapat} untuk seed yang sedang dipakai. */
    private final List<double[]> observed = new ArrayList<>();

    public RouteLengthCorrector(double targetM) {
        this.targetM = targetM;
        this.requestM = targetM;
    }

    /** Panjang yang diminta ke ORS untuk percobaan berikutnya. */
    public double requestM() {
        return requestM;
    }

    /** True kalau percobaan berikutnya harus memakai seed lain. */
    public boolean changeSeed() {
        return changeSeed;
    }

    public static boolean withinTolerance(double targetM, double actualM) {
        return targetM > 0 && Math.abs(actualM - targetM) / targetM <= TOLERANCE;
    }

    /**
     * Catat hasil percobaan.
     *
     * @return true kalau perlu minta ulang (panjang baru ada di {@link #requestM()}, dan
     * {@link #changeSeed()} mengatakan apakah seed-nya harus diganti)
     */
    public boolean onResult(double actualM) {
        attempt++;
        changeSeed = false;
        double diff = Math.abs(actualM - targetM);
        if (diff < bestDiff) {
            bestDiff = diff;
            bestAttempt = attempt;
            bestRequestM = requestM;
            bestActualM = actualM;
        }
        if (withinTolerance(targetM, actualM) || actualM <= 0) {
            return false;
        }
        observed.add(new double[]{requestM, actualM});
        if (retries < MAX_RETRIES) {
            double next = nextRequest(actualM);
            if (!alreadyRequested(next)) {
                requestM = next;
                retries++;
                return true;
            }
            // Panjang yang sama dengan seed yang sama memberi rute yang sama: langsung seed lain.
        }
        if (seeds < MAX_SEEDS && bestActualM > 0) {
            // Seed lain, mulai dari rasio diminta/didapat terbaik sejauh ini.
            seeds++;
            retries = 0;
            observed.clear();
            requestM = clamp(bestRequestM * targetM / bestActualM, requestM);
            changeSeed = true;
            return true;
        }
        return false;
    }

    private double nextRequest(double lastActualM) {
        double[] under = null;
        double[] over = null;
        for (double[] o : observed) {
            if (o[1] < targetM && (under == null || o[1] > under[1])) {
                under = o;
            } else if (o[1] > targetM && (over == null || o[1] < over[1])) {
                over = o;
            }
        }
        if (under != null && over != null && over[0] > under[0]) {
            // Interpolasi di antara hasil kependekan dan kepanjangan terdekat.
            double t = (targetM - under[1]) / (over[1] - under[1]);
            return under[0] + t * (over[0] - under[0]);
        }
        return clamp(requestM * targetM / lastActualM, requestM);
    }

    /** Panjang ini (selisih < 2%) sudah pernah diminta dengan seed yang sedang dipakai. */
    private boolean alreadyRequested(double lengthM) {
        for (double[] o : observed) {
            if (Math.abs(lengthM - o[0]) < o[0] * SAME_REQUEST) {
                return true;
            }
        }
        return false;
    }

    private static double clamp(double next, double previous) {
        return Math.max(previous * MIN_FACTOR, Math.min(previous * MAX_FACTOR, next));
    }

    /** Indeks percobaan (0 = pertama) yang hasilnya paling dekat dengan target. */
    public int bestAttempt() {
        return bestAttempt;
    }

    /** Ulang dengan seed yang sedang dipakai. */
    public int retries() {
        return retries;
    }

    /** Jumlah seed yang sudah dipakai. */
    public int seeds() {
        return seeds;
    }
}
