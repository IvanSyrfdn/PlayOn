package com.example.playon.domain;

import com.example.playon.db.RunEntity;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Statistik lari dalam satu rentang hari (minggu atau bulan berjalan), dalam zona waktu HP.
 * Minggu dimulai hari Senin (plan master bagian 11).
 */
public final class PeriodStats {

    /** Jarak per hari, indeks 0 = hari pertama rentang. */
    public final double[] distancePerDayM;
    public final double totalDistanceM;
    public final long totalDurationS;
    public final double totalElevGainM;
    public final int runCount;

    private PeriodStats(double[] perDay, double dist, long dur, double elev, int count) {
        this.distancePerDayM = perDay;
        this.totalDistanceM = dist;
        this.totalDurationS = dur;
        this.totalElevGainM = elev;
        this.runCount = count;
    }

    /** Senin 00:00 di minggu yang memuat {@code nowMs}. */
    public static long weekStart(long nowMs, TimeZone tz) {
        Calendar c = startOfDay(nowMs, tz);
        int dow = c.get(Calendar.DAY_OF_WEEK);           // Minggu = 1, Senin = 2
        int sinceMonday = (dow + 5) % 7;                  // Senin = 0 ... Minggu = 6
        c.add(Calendar.DAY_OF_MONTH, -sinceMonday);
        return c.getTimeInMillis();
    }

    /** Tanggal 1 jam 00:00 di bulan yang memuat {@code nowMs}. */
    public static long monthStart(long nowMs, TimeZone tz) {
        Calendar c = startOfDay(nowMs, tz);
        c.set(Calendar.DAY_OF_MONTH, 1);
        return c.getTimeInMillis();
    }

    /** Awal hari ke-{@code days} setelah {@code startMs} (aman untuk pergantian jam musim panas). */
    public static long addDays(long startMs, int days, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(startMs);
        c.add(Calendar.DAY_OF_MONTH, days);
        return c.getTimeInMillis();
    }

    /** Jumlah hari di bulan yang memuat {@code nowMs}. */
    public static int daysInMonth(long nowMs, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(nowMs);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    /**
     * Indeks hari {@code ts} dihitung dari {@code startMs} (hari pertama = 0), atau -1 kalau
     * sebelum rentang.
     */
    public static int dayIndex(long startMs, long ts, TimeZone tz) {
        if (ts < startMs) {
            return -1;
        }
        Calendar day = startOfDay(ts, tz);
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(startMs);
        int index = 0;
        while (c.before(day)) {
            c.add(Calendar.DAY_OF_MONTH, 1);
            index++;
        }
        return index;
    }

    /**
     * @param runs     lari selesai (startTs, actualDistM, durationS, elevGainM dipakai)
     * @param startMs  awal hari pertama rentang
     * @param days     jumlah hari dalam rentang (7 untuk minggu)
     */
    public static PeriodStats of(List<RunEntity> runs, long startMs, int days, TimeZone tz) {
        double[] perDay = new double[days];
        double dist = 0;
        long dur = 0;
        double elev = 0;
        int count = 0;
        if (runs != null) {
            for (RunEntity r : runs) {
                int i = dayIndex(startMs, r.startTs, tz);
                if (i < 0 || i >= days) {
                    continue;
                }
                perDay[i] += Math.max(0, r.actualDistM);
                dist += Math.max(0, r.actualDistM);
                dur += Math.max(0, r.durationS);
                elev += Math.max(0, r.elevGainM);
                count++;
            }
        }
        return new PeriodStats(perDay, dist, dur, elev, count);
    }

    private static Calendar startOfDay(long ms, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(ms);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }
}
