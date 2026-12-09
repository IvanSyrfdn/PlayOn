package com.example.playon.domain;

/**
 * Prompt Gemini berbahasa Indonesia (plan master bagian 10). Semua angka sudah dihitung app dan
 * ditulis apa adanya, supaya AI tidak perlu menghitung.
 */
public final class CoachPrompts {

    /** Instruksi sistem untuk saran dan evaluasi. */
    public static final String SYSTEM_COACH =
            "Kamu pelatih lari di aplikasi PlayOn. Tulis dalam bahasa Indonesia yang santai, hangat,"
                    + " dan jelas. Maksimal 3 kalimat pendek. Tanpa emoji, tanpa markdown, tanpa"
                    + " daftar, tanpa salam pembuka. Tulis angka dengan digit, misalnya 6:00 per km"
                    + " atau 5 km. Jangan mengarang angka di luar data yang diberikan. Jangan memberi"
                    + " saran medis.";

    /** Instruksi sistem untuk mengubah kalimat pencarian jadi JSON. */
    public static final String SYSTEM_QUERY =
            "Kamu mengubah permintaan rute lari berbahasa Indonesia atau Inggris menjadi JSON."
                    + " Jawab hanya dengan satu objek JSON tanpa teks lain.";

    private CoachPrompts() {
    }

    /**
     * Permintaan rute ke JSON {distanceM, timeS, preference}.
     *
     * @param avgPaceSecPerKm pace pengguna untuk memperkirakan jarak dari waktu; NaN kalau tidak ada
     */
    public static String query(String text, double avgPaceSecPerKm) {
        double pace = valid(avgPaceSecPerKm) ? avgPaceSecPerKm : RuleBasedCoach.DEFAULT_PACE_SEC_PER_KM;
        return "Permintaan pengguna: \"" + clean(text) + "\"\n\n"
                + "Isi JSON dengan kunci berikut:\n"
                + "- distanceM: jarak rute lari dalam meter (angka bulat).\n"
                + "- timeS: target waktu dalam detik, 0 kalau tidak disebut.\n"
                + "- preference: kata kunci singkat suasana rute (misalnya \"santai\", \"taman\","
                + " \"tanjakan\"), string kosong kalau tidak ada.\n\n"
                + "Aturan:\n"
                + "- Kalau hanya waktu yang disebut, perkirakan distanceM dari pace pengguna "
                + PaceCalculator.format(pace) + " per km.\n"
                + "- \"half marathon\" = 21097 m, \"marathon\" = 42195 m, \"10K\" = 10000 m.\n"
                + "- Kalau permintaannya bukan tentang lari atau rute, isi distanceM 0.\n"
                + "Contoh: \"lari santai setengah jam\" → {\"distanceM\": "
                + Math.round(1800 / pace * 1000 / 100) * 100
                + ", \"timeS\": 1800, \"preference\": \"santai\"}";
    }

    /** Saran singkat sebelum lari, setelah rute dipilih. */
    public static String preRun(RunFacts.PreRun f) {
        StringBuilder b = new StringBuilder("Beri saran sebelum lari ini dimulai, maksimal 2"
                + " kalimat pendek (total di bawah 200 karakter). Fokus ke strategi pace dan satu"
                + " hal praktis (pemanasan, minum, atau waktu).\n\n");
        b.append("Rute: loop ").append(km(f.distanceM)).append(".\n");
        double target = f.targetPaceSecPerKm();
        if (valid(target)) {
            b.append("Target: ").append(RunFormat.duration(f.targetTimeS))
                    .append(" (pace ").append(pace(target)).append(").\n");
        } else {
            b.append("Tanpa target waktu.\n");
        }
        if (valid(f.avgPaceSecPerKm)) {
            b.append("Pace rata-rata pengguna selama ini: ").append(pace(f.avgPaceSecPerKm)).append(".\n");
            b.append("Rata-rata jarak: ").append(km(f.avgDistanceM))
                    .append(", terjauh: ").append(km(f.longestM)).append(".\n");
        } else {
            b.append("Ini lari pertama pengguna di aplikasi.\n");
        }
        if (f.daysSinceLastRun >= 0) {
            b.append("Lari terakhir: ").append(daysAgo(f.daysSinceLastRun)).append(".\n");
        }
        b.append("Waktu sekarang: ").append(dayPart(f.hourOfDay)).append(".");
        return b.toString();
    }

    /** Evaluasi setelah lari, di Summary. */
    public static String postRun(RunFacts.PostRun f) {
        StringBuilder b = new StringBuilder("Tulis evaluasi singkat lari yang baru selesai:"
                + " satu hal yang bagus, satu hal untuk diperbaiki, dan satu saran untuk lari"
                + " berikutnya.\n\n");
        b.append("Jarak: ").append(km(f.distanceM)).append(f.withRoute ? " (mengikuti rute loop)" : " (lari bebas)")
                .append(".\n");
        b.append("Durasi: ").append(RunFormat.duration(f.durationS))
                .append(", pace rata-rata ").append(pace(f.avgPaceSecPerKm())).append(".\n");
        double target = f.targetPaceSecPerKm();
        if (valid(target)) {
            b.append("Target: ").append(km(f.targetDistM > 0 ? f.targetDistM : f.distanceM))
                    .append(" dalam ").append(RunFormat.duration(f.targetTimeS))
                    .append(" (pace ").append(pace(target)).append(").\n");
        } else if (f.targetDistM > 0) {
            b.append("Target jarak: ").append(km(f.targetDistM)).append(", tanpa target waktu.\n");
        }
        if (!f.splitPaces.isEmpty()) {
            b.append("Pace per km:");
            for (int i = 0; i < f.splitPaces.size(); i++) {
                b.append(i == 0 ? " " : ", ").append("km ").append(i + 1).append(' ')
                        .append(PaceCalculator.format(f.splitPaces.get(i)));
            }
            b.append(".\n");
        }
        if (f.elevGainM >= 1) {
            b.append("Elevation gain: ").append(RunFormat.meters(f.elevGainM)).append(" m.\n");
        }
        if (f.steps > 0 && f.durationS > 0) {
            b.append("Langkah: ").append(f.steps).append(" (cadence ")
                    .append(Math.round(f.steps / (f.durationS / 60.0))).append(" langkah/menit).\n");
        }
        if (valid(f.prevAvgPaceSecPerKm)) {
            b.append("Pace rata-rata lari sebelumnya: ").append(pace(f.prevAvgPaceSecPerKm)).append(".\n");
        } else {
            b.append("Ini lari pertama pengguna di aplikasi.\n");
        }
        b.append("Waktu lari: ").append(dayPart(f.hourOfDay)).append(".");
        return b.toString();
    }

    // ------------------------------------------------------------------ bantu

    static String km(double meters) {
        return RunFormat.km(meters) + " km";
    }

    static String pace(double secPerKm) {
        return PaceCalculator.format(secPerKm) + " per km";
    }

    static boolean valid(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v) && v > 0;
    }

    private static String daysAgo(int days) {
        if (days == 0) {
            return "hari ini";
        }
        if (days == 1) {
            return "kemarin";
        }
        return days + " hari lalu";
    }

    static String dayPart(int hour) {
        switch (DayPeriod.ofHour(hour)) {
            case MORNING:
                return "pagi";
            case MIDDAY:
                return "siang";
            case AFTERNOON:
                return "sore";
            default:
                return "malam";
        }
    }

    /** Kutip aman: tanda kutip dan baris baru dari pengguna tidak merusak prompt. */
    private static String clean(String text) {
        if (text == null) {
            return "";
        }
        String s = text.replace('"', '\'').replace('\n', ' ').trim();
        return s.length() > 200 ? s.substring(0, 200) : s;
    }
}
