package com.example.playon.coach;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.playon.coach.gemini.GeminiClient;
import com.example.playon.data.AppExecutors;
import com.example.playon.data.Callback;
import com.example.playon.domain.AiQuery;
import com.example.playon.domain.CoachPrompts;
import com.example.playon.domain.RouteQueryParser;
import com.example.playon.domain.RuleBasedCoach;
import com.example.playon.domain.RunFacts;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tiga pemakaian Gemini (plan master bagian 10): AI search, saran sebelum lari, dan evaluasi
 * setelah lari. Kalau Gemini gagal, jawaban diganti teks berbasis aturan, jadi layar selalu
 * mendapat isi. Kuota gratis kecil, jadi panggilan dihemat:
 * <ul>
 *     <li>AI search hanya memanggil Gemini kalau parser sederhana tidak menemukan jarak;</li>
 *     <li>saran sebelum lari di-cache per target (jarak dan waktu);</li>
 *     <li>evaluasi lari di bawah 1 km memakai aturan saja.</li>
 * </ul>
 */
public final class AiCoach {

    /** Lari lebih pendek dari ini tidak dievaluasi AI. */
    static final double MIN_AI_SUMMARY_M = 1000;
    private static final int TIP_CACHE_SIZE = 8;

    /** Teks untuk ditampilkan. {@code fromAi} false berarti teks cadangan berbasis aturan. */
    public static final class Text {
        public final String text;
        public final boolean fromAi;
        @Nullable public final GeminiClient.Error error;

        Text(String text, boolean fromAi, @Nullable GeminiClient.Error error) {
            this.text = text;
            this.fromAi = fromAi;
            this.error = error;
        }
    }

    /** Hasil AI search. {@code error} diisi kalau Gemini dicoba tapi gagal. */
    public static final class QueryResult {
        public final AiQuery query;
        public final boolean fromAi;
        @Nullable public final GeminiClient.Error error;

        QueryResult(AiQuery query, boolean fromAi, @Nullable GeminiClient.Error error) {
            this.query = query;
            this.fromAi = fromAi;
            this.error = error;
        }
    }

    private static final Map<String, String> TIP_CACHE = new LinkedHashMap<String, String>(
            TIP_CACHE_SIZE, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > TIP_CACHE_SIZE;
        }
    };

    private AiCoach() {
    }

    // ------------------------------------------------------------------ AI search

    /**
     * Ubah kalimat jadi target rute. Kalimat yang sudah jelas ("5 km dalam 30 menit") langsung
     * dibaca parser tanpa Gemini.
     *
     * @param paceSecPerKm pace pengguna untuk memperkirakan jarak dari waktu
     */
    public static GeminiClient.Request parseQuery(String text, double paceSecPerKm,
                                                  @NonNull Callback<QueryResult> callback) {
        if (RouteQueryParser.parse(text).hasDistance()) {
            AiQuery q = AiQuery.fromParser(text, paceSecPerKm);
            AppExecutors.main(() -> callback.onResult(new QueryResult(q, false, null)));
            return null;
        }
        return GeminiClient.generate(CoachPrompts.SYSTEM_QUERY,
                CoachPrompts.query(text, paceSecPerKm), true, r -> {
                    AiQuery ai = r.isOk() ? AiQuery.fromJson(r.text) : null;
                    if (ai != null) {
                        callback.onResult(new QueryResult(ai, true, null));
                    } else {
                        callback.onResult(new QueryResult(AiQuery.fromParser(text, paceSecPerKm),
                                false, r.isOk() ? GeminiClient.Error.FAILED : r.error));
                    }
                });
    }

    // ------------------------------------------------------------------ sebelum lari

    /** Teks saran yang sudah ada di cache untuk target ini, atau null. */
    @Nullable
    public static synchronized String cachedTip(RunFacts.PreRun f) {
        return TIP_CACHE.get(tipKey(f));
    }

    public static GeminiClient.Request preRunTip(RunFacts.PreRun f, @NonNull Callback<Text> callback) {
        String key = tipKey(f);
        String cached = cachedTip(f);
        if (cached != null) {
            AppExecutors.main(() -> callback.onResult(new Text(cached, true, null)));
            return null;
        }
        return GeminiClient.generate(CoachPrompts.SYSTEM_COACH, CoachPrompts.preRun(f), false, r -> {
            if (r.isOk()) {
                String text = tidy(r.text);
                synchronized (AiCoach.class) {
                    TIP_CACHE.put(key, text);
                }
                callback.onResult(new Text(text, true, null));
            } else {
                callback.onResult(new Text(RuleBasedCoach.preRunTip(f), false, r.error));
            }
        });
    }

    /** Saran yang sama untuk jarak (per 100 m) dan target waktu yang sama. */
    static String tipKey(RunFacts.PreRun f) {
        return Math.round(f.distanceM / 100.0) + "/" + f.targetTimeS;
    }

    // ------------------------------------------------------------------ setelah lari

    public static GeminiClient.Request runSummary(RunFacts.PostRun f, @NonNull Callback<Text> callback) {
        if (f.distanceM < MIN_AI_SUMMARY_M) {
            String text = RuleBasedCoach.runSummary(f);
            AppExecutors.main(() -> callback.onResult(new Text(text, false, null)));
            return null;
        }
        return GeminiClient.generate(CoachPrompts.SYSTEM_COACH, CoachPrompts.postRun(f), false, r -> {
            if (r.isOk()) {
                callback.onResult(new Text(tidy(r.text), true, null));
            } else {
                callback.onResult(new Text(RuleBasedCoach.runSummary(f), false, r.error));
            }
        });
    }

    /** Buang markdown dan spasi berlebih dari jawaban model. */
    static String tidy(String text) {
        return text.replace("**", "").replace("*", "").replace("#", "")
                .replaceAll("\\s+", " ").trim();
    }
}
