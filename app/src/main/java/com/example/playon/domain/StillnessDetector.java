package com.example.playon.domain;

import java.util.ArrayDeque;

/**
 * Deteksi diam dari accelerometer. Yang dilihat adalah seberapa besar magnitudo percepatan
 * (termasuk gravitasi) bergoyang dalam jendela waktu pendek: HP yang dibawa lari atau jalan
 * bergoyang kuat, HP yang dipegang orang berdiri hampir tidak.
 */
public final class StillnessDetector {

    /** Panjang jendela pengamatan. */
    public static final long WINDOW_MS = 2000;
    /** Simpangan baku magnitudo di bawah ini dianggap diam (m/s²). Jalan pelan ~1, lari 3 ke atas. */
    public static final double STILL_STD_MPS2 = 0.5;
    /** Jumlah sampel minimum dalam jendela sebelum memberi keputusan. */
    public static final int MIN_SAMPLES = 5;

    private final ArrayDeque<Long> times = new ArrayDeque<>();
    private final ArrayDeque<Double> values = new ArrayDeque<>();
    private double sum;
    private double sumSq;
    private boolean still;

    /**
     * Masukkan satu sampel accelerometer.
     *
     * @return true kalau saat ini dianggap diam
     */
    public boolean add(float x, float y, float z, long tsMs) {
        double magnitude = Math.sqrt((double) x * x + (double) y * y + (double) z * z);
        times.addLast(tsMs);
        values.addLast(magnitude);
        sum += magnitude;
        sumSq += magnitude * magnitude;

        while (!times.isEmpty() && tsMs - times.peekFirst() > WINDOW_MS) {
            times.removeFirst();
            double old = values.removeFirst();
            sum -= old;
            sumSq -= old * old;
        }
        int n = values.size();
        if (n >= MIN_SAMPLES) {
            double mean = sum / n;
            double variance = Math.max(0, sumSq / n - mean * mean);
            still = Math.sqrt(variance) < STILL_STD_MPS2;
        }
        return still;
    }

    public boolean isStill() {
        return still;
    }

    public void reset() {
        times.clear();
        values.clear();
        sum = 0;
        sumSq = 0;
        still = false;
    }
}
