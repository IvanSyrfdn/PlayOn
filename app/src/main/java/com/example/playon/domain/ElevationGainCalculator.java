package com.example.playon.domain;

/**
 * Elevation gain dari ketinggian yang naik-turun kecil-kecil (barometer atau GPS).
 * Ketinggian dihaluskan dulu, lalu kenaikan baru dihitung kalau sudah melewati ambang
 * dari titik terendah terakhir. Dengan begitu getaran angka tidak ikut terjumlah.
 */
public final class ElevationGainCalculator {

    /** Ambang untuk barometer (lebih presisi). */
    public static final double BARO_THRESHOLD_M = 2.0;
    /** Ambang untuk altitude GPS (lebih kasar). */
    public static final double GPS_THRESHOLD_M = 5.0;
    /** Penghalus untuk barometer (sampel rapat, beberapa per detik). */
    public static final double BARO_ALPHA = 0.1;
    /** Penghalus untuk GPS (satu sampel per detik). */
    public static final double GPS_ALPHA = 0.3;

    private final double thresholdM;
    private final double alpha;

    private double smoothed = Double.NaN;
    private double reference = Double.NaN;
    private double gainM;

    public ElevationGainCalculator(double thresholdM, double alpha) {
        this.thresholdM = thresholdM;
        this.alpha = alpha;
    }

    public static ElevationGainCalculator forBarometer() {
        return new ElevationGainCalculator(BARO_THRESHOLD_M, BARO_ALPHA);
    }

    public static ElevationGainCalculator forGps() {
        return new ElevationGainCalculator(GPS_THRESHOLD_M, GPS_ALPHA);
    }

    /** Masukkan satu ketinggian (meter). Nilai NaN diabaikan. */
    public void add(double altitudeM) {
        if (Double.isNaN(altitudeM) || Double.isInfinite(altitudeM)) {
            return;
        }
        smoothed = Double.isNaN(smoothed) ? altitudeM : smoothed + alpha * (altitudeM - smoothed);
        if (Double.isNaN(reference)) {
            reference = smoothed;
            return;
        }
        if (smoothed - reference >= thresholdM) {
            gainM += smoothed - reference;
            reference = smoothed;
        } else if (smoothed < reference) {
            // Turun: titik acuan ikut turun, supaya tanjakan berikutnya dihitung dari bawah.
            reference = smoothed;
        }
    }

    /**
     * Lupakan ketinggian terakhir tanpa menghapus total. Dipanggil setelah pause, supaya naik
     * lift atau tangga saat pause tidak ikut terhitung.
     */
    public void resetBaseline() {
        smoothed = Double.NaN;
        reference = Double.NaN;
    }

    public double getGainM() {
        return gainM;
    }
}
