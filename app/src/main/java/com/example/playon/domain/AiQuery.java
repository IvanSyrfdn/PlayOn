package com.example.playon.domain;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Hasil AI search: {distanceM, timeS, preference} (plan master bagian 10). Bisa dari JSON Gemini
 * atau dari parser sederhana sebagai cadangan.
 */
public final class AiQuery {

    /** Jarak 0 berarti permintaan tidak dipahami sebagai rute. */
    public final double distanceM;
    public final int timeS;
    /** Kata kunci suasana rute dari AI, string kosong kalau tidak ada. */
    public final String preference;

    public AiQuery(double distanceM, int timeS, String preference) {
        this.distanceM = Double.isNaN(distanceM) || distanceM < 0 ? 0 : distanceM;
        this.timeS = Math.max(0, timeS);
        this.preference = preference == null ? "" : preference.trim();
    }

    public boolean hasDistance() {
        return distanceM > 0;
    }

    /**
     * Baca JSON jawaban Gemini. Toleran terhadap pagar ```json dan teks di sekitar objek.
     *
     * @return null kalau tidak ada objek JSON yang bisa dibaca
     */
    public static AiQuery fromJson(String text) {
        if (text == null) {
            return null;
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            JsonElement el = JsonParser.parseString(text.substring(start, end + 1));
            if (!el.isJsonObject()) {
                return null;
            }
            JsonObject o = el.getAsJsonObject();
            double dist = number(o, "distanceM");
            double time = number(o, "timeS");
            String pref = o.has("preference") && o.get("preference").isJsonPrimitive()
                    ? o.get("preference").getAsString() : "";
            return new AiQuery(dist, (int) Math.round(time), pref);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Cadangan tanpa AI: parser "X km Y menit". Kalau hanya waktu yang disebut ("lari 30 menit"),
     * jarak diperkirakan dari pace pengguna.
     */
    public static AiQuery fromParser(String text, double paceSecPerKm) {
        RouteQueryParser.Query q = RouteQueryParser.parse(text);
        double dist = q.distanceM;
        if (dist <= 0 && q.timeS > 0) {
            dist = estimateDistanceM(q.timeS, paceSecPerKm);
        }
        return new AiQuery(dist, q.timeS, "");
    }

    /** Jarak dari waktu dan pace, dibulatkan ke 100 m. */
    public static double estimateDistanceM(int timeS, double paceSecPerKm) {
        double pace = CoachPrompts.valid(paceSecPerKm) ? paceSecPerKm
                : RuleBasedCoach.DEFAULT_PACE_SEC_PER_KM;
        if (timeS <= 0) {
            return 0;
        }
        return Math.round(timeS / pace * 10.0) * 100.0;
    }

    private static double number(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonPrimitive()) {
            return 0;
        }
        try {
            return o.get(key).getAsDouble();
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
