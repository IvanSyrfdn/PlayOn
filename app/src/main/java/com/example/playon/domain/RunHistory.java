package com.example.playon.domain;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Ringkasan riwayat lari untuk coach dan saran rute: pace rata-rata, jarak rata-rata, terjauh,
 * dan hari sejak lari terakhir. Lari di bawah 500 m tidak dihitung.
 */
public final class RunHistory {

    /** Satu lari selesai. */
    public static final class Entry {
        public final double distanceM;
        public final int durationS;
        public final long startTs;

        public Entry(double distanceM, int durationS, long startTs) {
            this.distanceM = distanceM;
            this.durationS = durationS;
            this.startTs = startTs;
        }
    }

    /** NaN kalau belum ada lari yang dihitung. */
    public final double avgPaceSecPerKm;
    /** 0 kalau belum ada. */
    public final double avgDistanceM;
    public final double longestM;
    /** -1 kalau belum pernah lari. */
    public final int daysSinceLastRun;
    public final int count;

    private RunHistory(double avgPace, double avgDist, double longest, int days, int count) {
        this.avgPaceSecPerKm = avgPace;
        this.avgDistanceM = avgDist;
        this.longestM = longest;
        this.daysSinceLastRun = days;
        this.count = count;
    }

    /** @param runs lari selesai, urutan bebas (lari yang sedang dievaluasi dibuang pemanggil) */
    public static RunHistory of(List<Entry> runs, long nowMs, TimeZone tz) {
        double dist = 0;
        long time = 0;
        double longest = 0;
        long lastTs = -1;
        int n = 0;
        if (runs != null) {
            for (Entry e : runs) {
                if (e == null || e.distanceM < RouteSuggester.MIN_RUN_M || e.durationS <= 0) {
                    continue;
                }
                dist += e.distanceM;
                time += e.durationS;
                longest = Math.max(longest, e.distanceM);
                lastTs = Math.max(lastTs, e.startTs);
                n++;
            }
        }
        if (n == 0) {
            return new RunHistory(Double.NaN, 0, 0, -1, 0);
        }
        int days = Math.max(0, PeriodStats.dayIndex(startOfDay(lastTs, tz), nowMs, tz));
        return new RunHistory(time / (dist / 1000.0), dist / n, longest, days, n);
    }

    private static long startOfDay(long ts, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(ts);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
}
