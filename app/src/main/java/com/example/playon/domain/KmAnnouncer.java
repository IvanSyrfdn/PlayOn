package com.example.playon.domain;

/**
 * Coach per km (plan master bagian 9): memberi tahu saat jarak melewati kilometer bulat, dengan
 * waktu kilometer itu, dan selisih pace rata-rata terhadap target kalau ada target waktu.
 */
public final class KmAnnouncer {

    /** Selisih pace di bawah ini dianggap sesuai target. */
    public static final double PACE_TOLERANCE_SEC = 15;

    /** Satu pengumuman kilometer. */
    public static final class Split {
        public final int km;
        /** Waktu kilometer terakhir, detik. */
        public final int splitS;
        /** Total waktu lari, detik. */
        public final int totalS;
        /**
         * Pace rata-rata dikurangi target pace (detik per km): positif = lebih lambat. 0 kalau
         * dalam toleransi atau tanpa target.
         */
        public final int deviationS;

        Split(int km, int splitS, int totalS, int deviationS) {
            this.km = km;
            this.splitS = splitS;
            this.totalS = totalS;
            this.deviationS = deviationS;
        }
    }

    private final double targetPaceSecPerKm;
    private int lastKm;
    private int lastKmTotalS;

    /** @param targetPaceSecPerKm target pace, NaN atau ≤ 0 kalau tanpa target waktu */
    public KmAnnouncer(double targetPaceSecPerKm) {
        this.targetPaceSecPerKm = targetPaceSecPerKm;
    }

    /** Lari yang dipulihkan: kilometer yang sudah lewat tidak diumumkan lagi. */
    public void skipTo(double distanceM, int durationS) {
        lastKm = (int) Math.floor(distanceM / 1000.0);
        lastKmTotalS = durationS;
    }

    /** @return pengumuman kalau baru melewati kilometer bulat, selain itu null */
    public Split onProgress(double distanceM, int durationS) {
        int km = (int) Math.floor(distanceM / 1000.0);
        if (km <= lastKm) {
            return null;
        }
        // Kalau melompati beberapa km sekaligus (GPS terputus), hanya km terakhir diumumkan.
        int split = (durationS - lastKmTotalS) / (km - lastKm);
        lastKm = km;
        lastKmTotalS = durationS;
        int deviation = 0;
        if (targetPaceSecPerKm > 0 && distanceM > 0) {
            double avg = durationS / (distanceM / 1000.0);
            double diff = avg - targetPaceSecPerKm;
            if (Math.abs(diff) >= PACE_TOLERANCE_SEC) {
                deviation = (int) Math.round(diff);
            }
        }
        return new Split(km, split, durationS, deviation);
    }
}
