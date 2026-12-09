package com.example.playon.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Fakta lari yang dikirim ke coach (Gemini atau berbasis aturan). Semua angka sudah dihitung
 * app; AI hanya merangkai kalimat, tidak menghitung sendiri.
 */
public final class RunFacts {

    private RunFacts() {
    }

    /** Untuk saran sebelum lari, setelah rute dipilih. */
    public static final class PreRun {
        /** Panjang rute (meter). */
        public double distanceM;
        /** Target waktu (detik), 0 kalau tanpa target. */
        public int targetTimeS;
        /** Pace rata-rata lari sebelumnya (detik per km), NaN kalau belum ada riwayat. */
        public double avgPaceSecPerKm = Double.NaN;
        /** Rata-rata jarak lari sebelumnya (meter), 0 kalau belum ada riwayat. */
        public double avgDistanceM;
        /** Jarak terjauh yang pernah dilari (meter), 0 kalau belum ada. */
        public double longestM;
        /** Hari sejak lari terakhir, -1 kalau belum pernah lari. */
        public int daysSinceLastRun = -1;
        /** Jam sekarang (0–23). */
        public int hourOfDay;

        public double targetPaceSecPerKm() {
            return PaceCalculator.targetPaceSecPerKm(distanceM, targetTimeS);
        }
    }

    /** Untuk evaluasi setelah lari, di Summary. */
    public static final class PostRun {
        public double distanceM;
        public int durationS;
        public double targetDistM;
        public int targetTimeS;
        /** Pace per km yang sudah selesai, urut dari km 1. */
        public List<Double> splitPaces = new ArrayList<>();
        public double elevGainM;
        /** -1 kalau tidak ada data langkah. */
        public int steps = -1;
        /** Pace rata-rata lari-lari sebelumnya, NaN kalau ini lari pertama. */
        public double prevAvgPaceSecPerKm = Double.NaN;
        public boolean withRoute;
        public int hourOfDay;

        public double avgPaceSecPerKm() {
            return PaceCalculator.targetPaceSecPerKm(distanceM, durationS);
        }

        public double targetPaceSecPerKm() {
            return PaceCalculator.targetPaceSecPerKm(
                    targetDistM > 0 ? targetDistM : distanceM, targetTimeS);
        }
    }
}
