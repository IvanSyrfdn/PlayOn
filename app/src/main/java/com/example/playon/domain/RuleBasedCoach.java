package com.example.playon.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Teks saran dan evaluasi berbasis aturan: dipakai kalau Gemini gagal, offline, kuota habis,
 * atau belum ada key (plan master bagian 10). Maksimal 3 kalimat, sama seperti jawaban AI.
 */
public final class RuleBasedCoach {

    /** Pace acuan kalau belum ada riwayat: 7:00 per km. */
    public static final double DEFAULT_PACE_SEC_PER_KM = 420;
    /** Selisih pace (detik per km) yang masih dianggap "sama". */
    static final double SAME_PACE_S = 20;
    /** Di bawah jarak ini, evaluasi pace per km belum berarti. */
    static final double SHORT_RUN_M = 1000;

    private RuleBasedCoach() {
    }

    // ------------------------------------------------------------------ sebelum lari

    public static String preRunTip(RunFacts.PreRun f) {
        List<String> s = new ArrayList<>();
        boolean hasHistory = CoachPrompts.valid(f.avgPaceSecPerKm);
        double target = f.targetPaceSecPerKm();
        String dist = CoachPrompts.km(f.distanceM);

        if (!hasHistory) {
            s.add("Lari pertamamu di PlayOn: mulai pelan 2–3 menit pertama, lalu cari pace yang"
                    + " masih nyaman sambil bernapas teratur.");
            if (CoachPrompts.valid(target)) {
                s.add("Target " + PaceCalculator.format(target) + " per km untuk " + dist
                        + " cukup dijadikan patokan, bukan keharusan.");
            }
        } else if (CoachPrompts.valid(target)) {
            double diff = f.avgPaceSecPerKm - target;   // positif = target lebih cepat dari biasa
            String t = PaceCalculator.format(target);
            String avg = PaceCalculator.format(f.avgPaceSecPerKm);
            if (diff > SAME_PACE_S) {
                s.add("Target " + t + " per km lebih cepat " + Math.round(diff)
                        + " detik dari pace biasamu (" + avg + "), jadi mulai di sekitar " + avg
                        + " dan naikkan pelan setelah km pertama.");
            } else if (diff < -SAME_PACE_S) {
                s.add("Target " + t + " per km lebih santai dari pace biasamu (" + avg
                        + "), cocok untuk lari pemulihan; tahan diri supaya tidak terlalu cepat di awal.");
            } else {
                s.add("Target " + t + " per km mirip pace biasamu, jadi jaga ritme stabil dari awal"
                        + " sampai akhir.");
            }
        } else if (f.longestM > 0 && f.distanceM > f.longestM * 1.1) {
            s.add("Rute " + dist + " ini lebih jauh dari lari terjauhmu (" + CoachPrompts.km(f.longestM)
                    + "), jadi mulai lebih pelan dari " + PaceCalculator.format(f.avgPaceSecPerKm)
                    + " per km dan simpan tenaga untuk km terakhir.");
        } else {
            s.add("Tanpa target waktu, lari saja di pace nyaman sekitar "
                    + PaceCalculator.format(f.avgPaceSecPerKm) + " per km untuk rute " + dist + " ini.");
        }

        if (f.daysSinceLastRun >= 4) {
            s.add("Sudah " + f.daysSinceLastRun + " hari tidak lari, jadi pemanasan 5 menit dulu.");
        } else if (DayPeriod.ofHour(f.hourOfDay) == DayPeriod.MIDDAY) {
            s.add("Siang begini panas, bawa air minum dan cari jalur yang teduh.");
        } else if (f.distanceM >= 8000) {
            s.add("Untuk jarak sejauh ini, bawa air minum.");
        } else {
            s.add("Pemanasan ringan 3–5 menit sebelum menekan Start.");
        }
        return join(s);
    }

    // ------------------------------------------------------------------ setelah lari

    public static String runSummary(RunFacts.PostRun f) {
        String dist = CoachPrompts.km(f.distanceM);
        String time = RunFormat.duration(f.durationS);
        double avg = f.avgPaceSecPerKm();
        if (f.distanceM < SHORT_RUN_M || !CoachPrompts.valid(avg)) {
            return "Lari singkat " + dist + " dalam " + time + ". Evaluasi pace per km muncul setelah"
                    + " lari minimal 1 km, jadi coba sedikit lebih jauh lain kali.";
        }
        List<String> s = new ArrayList<>();
        s.add("Kamu menyelesaikan " + dist + " dalam " + time + " dengan pace rata-rata "
                + PaceCalculator.format(avg) + " per km.");

        double target = f.targetPaceSecPerKm();
        if (CoachPrompts.valid(target)) {
            long diff = Math.round(avg - target);   // positif = lebih lambat dari target
            String t = PaceCalculator.format(target);
            if (diff <= 0) {
                s.add("Target pace " + t + " tercapai" + (diff < 0 ? ", " + (-diff)
                        + " detik per km lebih cepat." : " dengan pas."));
            } else if (diff <= 15) {
                s.add("Hampir tepat di target " + t + ", hanya selisih " + diff + " detik per km.");
            } else {
                s.add("Masih " + diff + " detik per km di belakang target " + t
                        + ", jadi coba mulai lebih rata dan jangan habis di awal.");
            }
        } else if (f.splitPaces.size() >= 2) {
            s.add(splitSentence(f.splitPaces));
        }

        if (CoachPrompts.valid(f.prevAvgPaceSecPerKm)) {
            double vsPrev = avg - f.prevAvgPaceSecPerKm;
            if (vsPrev < -5) {
                s.add("Ini lebih cepat dari rata-ratamu (" + PaceCalculator.format(f.prevAvgPaceSecPerKm)
                        + "), jadi istirahat cukup sebelum lari berikutnya.");
            } else if (vsPrev > 30) {
                s.add("Pace hari ini lebih santai dari biasanya, cocok sebagai lari pemulihan.");
            } else {
                s.add("Untuk lari berikutnya, coba tambah jarak sekitar 10% dengan pace yang sama.");
            }
        } else {
            s.add("Ini lari pertamamu di PlayOn, jadikan patokan untuk lari berikutnya.");
        }
        return join(s.subList(0, Math.min(3, s.size())));
    }

    /** Kalimat tentang pola pace per km: negative split, konsisten, atau melambat. */
    static String splitSentence(List<Double> paces) {
        double first = paces.get(0);
        double last = paces.get(paces.size() - 1);
        double min = Double.MAX_VALUE;
        double max = 0;
        int slowest = 0;
        for (int i = 0; i < paces.size(); i++) {
            double p = paces.get(i);
            min = Math.min(min, p);
            if (p > max) {
                max = p;
                slowest = i;
            }
        }
        if (last < first - 5) {
            return "Km terakhir lebih cepat dari km pertama (negative split), tanda tenagamu"
                    + " terbagi dengan baik.";
        }
        if (max - min <= SAME_PACE_S) {
            return "Pace per km sangat konsisten, selisih tercepat dan terlambat hanya "
                    + Math.round(max - min) + " detik.";
        }
        return "Pace paling turun di km " + (slowest + 1) + " (" + PaceCalculator.format(max)
                + "), jadi coba mulai sedikit lebih pelan supaya tenaga cukup sampai akhir.";
    }

    private static String join(List<String> sentences) {
        StringBuilder b = new StringBuilder();
        for (String s : sentences) {
            if (b.length() > 0) {
                b.append(' ');
            }
            b.append(s);
        }
        return b.toString();
    }
}
