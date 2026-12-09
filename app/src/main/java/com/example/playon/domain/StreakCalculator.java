package com.example.playon.domain;

import com.example.playon.db.RunEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * Streak ramah rest day (plan master bagian 11).
 *
 * <ul>
 *   <li>Hari lari: ada lari ≥ 1 km atau ≥ 10 menit pada hari itu.</li>
 *   <li>Hari aman: hari lari atau hari yang dipulihkan.</li>
 *   <li>Streak putus kalau ada 3 hari berturut-turut tanpa hari aman. Hari ketiga itu disebut
 *       hari putus, yaitu hari aman terakhir + 3.</li>
 *   <li>Angka streak = jumlah hari lari (bukan hari pulih) di rangkaian yang masih hidup.</li>
 *   <li>Jatah pemulihan per bulan: 1, ditambah 1 setiap kali angka streak menyentuh kelipatan 10
 *       pada hari lari di bulan itu, dikurangi pemulihan yang dipakai di bulan itu.</li>
 *   <li>Pemulihan menandai hari putus sebagai aman, paling lambat 2 hari setelah hari putus.</li>
 * </ul>
 */
public final class StreakCalculator {

    public static final double MIN_RUN_DIST_M = 1000;
    public static final int MIN_RUN_DURATION_S = 600;
    /** Rest day maksimal berturut-turut; hari berikutnya memutus streak. */
    public static final int MAX_REST_DAYS = 2;
    /** Pemulihan masih bisa sampai sekian hari setelah hari putus. */
    public static final int REPAIR_WINDOW_DAYS = 2;
    public static final int BONUS_EVERY = 10;

    public enum DayState { RUN, REPAIRED, REST, NONE }

    /** Satu pemulihan: hari yang dianggap aman dan tanggal tombol ditekan. */
    public static final class Repair {
        public final LocalDate day;
        public final LocalDate usedOn;

        public Repair(LocalDate day, LocalDate usedOn) {
            this.day = day;
            this.usedOn = usedOn;
        }
    }

    public static final class Result {
        public final LocalDate today;
        /** Jumlah hari lari di streak yang masih hidup, 0 kalau putus. */
        public int count;
        public boolean alive;
        public boolean ranToday;
        /** Hari terakhir untuk lari supaya streak tidak putus (null kalau tidak hidup). */
        public LocalDate deadline;
        /** Hari putus yang masih bisa dipulihkan (terlepas dari sisa jatah), atau null. */
        public LocalDate repairableDay;
        /** Hari terakhir tombol "Nyalakan lagi" bisa ditekan. */
        public LocalDate repairDeadline;
        /** Angka streak kalau hari putus dipulihkan. */
        public int countIfRepaired;
        public int quotaTotal;
        public int quotaUsed;

        private final TreeSet<LocalDate> runDays;
        private final TreeSet<LocalDate> repaired;
        private final TreeSet<LocalDate> safe;

        Result(LocalDate today, TreeSet<LocalDate> runDays, TreeSet<LocalDate> repaired,
               TreeSet<LocalDate> safe) {
            this.today = today;
            this.runDays = runDays;
            this.repaired = repaired;
            this.safe = safe;
        }

        public int quotaLeft() {
            return Math.max(0, quotaTotal - quotaUsed);
        }

        /** Tombol "Nyalakan lagi" tampil kalau ada hari putus yang masih dalam batas waktu. */
        public boolean canRepair() {
            return repairableDay != null && quotaLeft() > 0;
        }

        /** Sisa hari sebelum batas lari: 0 = harus lari hari ini. -1 kalau tidak hidup. */
        public int daysLeft() {
            return deadline == null ? -1 : (int) ChronoUnit.DAYS.between(today, deadline);
        }

        /** Tampilan satu tanggal di kalender. */
        public DayState state(LocalDate d) {
            if (runDays.contains(d)) {
                return DayState.RUN;
            }
            if (repaired.contains(d)) {
                return DayState.REPAIRED;
            }
            if (d.isAfter(today)) {
                return DayState.NONE;
            }
            LocalDate prev = safe.lower(d);
            if (prev == null || gap(prev, d) > MAX_REST_DAYS) {
                return DayState.NONE;
            }
            // Rest day hanya "aman" kalau rangkaiannya tidak putus setelahnya.
            LocalDate next = safe.higher(d);
            boolean kept = next != null
                    ? gap(prev, next) <= MAX_REST_DAYS + 1
                    : gap(prev, today) <= MAX_REST_DAYS + 1;
            return kept ? DayState.REST : DayState.NONE;
        }
    }

    private StreakCalculator() {
    }

    public static boolean isRunDay(double distanceM, long durationS) {
        return distanceM >= MIN_RUN_DIST_M || durationS >= MIN_RUN_DURATION_S;
    }

    /** Tanggal lokal dari lari yang memenuhi syarat hari lari. */
    public static List<LocalDate> runDays(Collection<RunEntity> runs, ZoneId zone) {
        List<LocalDate> days = new ArrayList<>();
        if (runs != null) {
            for (RunEntity r : runs) {
                if (isRunDay(r.actualDistM, r.durationS)) {
                    days.add(Instant.ofEpochMilli(r.startTs).atZone(zone).toLocalDate());
                }
            }
        }
        return days;
    }

    public static Result compute(Collection<LocalDate> runDays, Collection<Repair> repairs,
                                 LocalDate today) {
        TreeSet<LocalDate> runs = new TreeSet<>();
        for (LocalDate d : runDays) {
            if (!d.isAfter(today)) {
                runs.add(d);
            }
        }
        TreeSet<LocalDate> repaired = new TreeSet<>();
        YearMonth month = YearMonth.from(today);
        int used = 0;
        if (repairs != null) {
            for (Repair r : repairs) {
                if (!r.day.isAfter(today)) {
                    repaired.add(r.day);
                }
                if (r.usedOn != null && YearMonth.from(r.usedOn).equals(month)) {
                    used++;
                }
            }
        }
        TreeSet<LocalDate> safe = new TreeSet<>(runs);
        safe.addAll(repaired);

        Result result = new Result(today, runs, repaired, safe);
        result.quotaUsed = used;

        // Telusuri rangkaian hari aman dari yang terlama.
        int bonus = 0;
        int chainRuns = 0;
        int prevChainRuns = 0;
        LocalDate prevChainLast = null;
        LocalDate last = null;
        for (LocalDate d : safe) {
            if (last != null && gap(last, d) > MAX_REST_DAYS + 1) {
                prevChainRuns = chainRuns;
                prevChainLast = last;
                chainRuns = 0;
            }
            if (runs.contains(d)) {
                chainRuns++;
                if (chainRuns % BONUS_EVERY == 0 && YearMonth.from(d).equals(month)) {
                    bonus++;
                }
            }
            last = d;
        }
        result.quotaTotal = 1 + bonus;
        if (last == null) {
            return result;
        }

        result.ranToday = runs.contains(today);
        LocalDate breakDay;
        int brokenRuns;
        if (gap(last, today) <= MAX_REST_DAYS + 1) {
            result.alive = true;
            result.count = chainRuns;
            result.deadline = last.plusDays(MAX_REST_DAYS + 1);
            // Rangkaian sebelumnya mungkin baru saja putus dan masih bisa disambung.
            breakDay = prevChainLast == null ? null : prevChainLast.plusDays(MAX_REST_DAYS + 1);
            brokenRuns = prevChainRuns;
        } else {
            breakDay = last.plusDays(MAX_REST_DAYS + 1);
            brokenRuns = chainRuns;
            chainRuns = 0;
        }
        if (breakDay != null && breakDay.isBefore(today)
                && gap(breakDay, today) <= REPAIR_WINDOW_DAYS) {
            result.repairableDay = breakDay;
            result.repairDeadline = breakDay.plusDays(REPAIR_WINDOW_DAYS);
            result.countIfRepaired = brokenRuns + chainRuns;
        }
        return result;
    }

    private static long gap(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to);
    }
}
