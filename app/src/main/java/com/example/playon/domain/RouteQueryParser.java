package com.example.playon.domain;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser sederhana untuk kalimat seperti "5 km dalam 30 menit" (plan master bagian 10). Dipakai
 * di search bar sebelum ada AI, dan sebagai cadangan kalau AI gagal atau offline.
 *
 * <p>Jarak: "5 km", "3,5km", "5 kilo", "800 m". Waktu: "30 menit", "30 mnt", "1 jam",
 * "1 jam 15 menit", "1,5 jam". Desimal boleh pakai koma atau titik.
 */
public final class RouteQueryParser {

    /** Hasil parse. Jarak 0 berarti kalimat tidak dipahami sebagai permintaan rute. */
    public static final class Query {
        public final double distanceM;
        public final int timeS;

        Query(double distanceM, int timeS) {
            this.distanceM = distanceM;
            this.timeS = timeS;
        }

        public boolean hasDistance() {
            return distanceM > 0;
        }
    }

    private static final String NUM = "(\\d+(?:[.,]\\d+)?)";
    private static final Pattern KM = Pattern.compile(
            NUM + "\\s*(?:km|kilo(?:meter)?)\\b");
    private static final Pattern METER = Pattern.compile(
            NUM + "\\s*(?:m|meter)\\b");
    private static final Pattern HOUR = Pattern.compile(
            NUM + "\\s*(?:jam|j|hours?|h)\\b");
    private static final Pattern MINUTE = Pattern.compile(
            NUM + "\\s*(?:menit|mnt|min(?:ute)?s?)\\b");

    private RouteQueryParser() {
    }

    public static Query parse(String text) {
        if (text == null) {
            return new Query(0, 0);
        }
        String s = text.toLowerCase(Locale.ROOT);

        double distanceM = 0;
        Matcher km = KM.matcher(s);
        if (km.find()) {
            distanceM = number(km.group(1)) * 1000;
        } else {
            Matcher m = METER.matcher(s);
            if (m.find()) {
                distanceM = number(m.group(1));
            }
        }

        double seconds = 0;
        Matcher h = HOUR.matcher(s);
        if (h.find()) {
            seconds += number(h.group(1)) * 3600;
        }
        Matcher min = MINUTE.matcher(s);
        if (min.find()) {
            seconds += number(min.group(1)) * 60;
        }
        if (Double.isNaN(distanceM) || distanceM < 0) {
            distanceM = 0;
        }
        if (Double.isNaN(seconds) || seconds < 0) {
            seconds = 0;
        }
        return new Query(distanceM, (int) Math.round(seconds));
    }

    private static double number(String raw) {
        try {
            return Double.parseDouble(raw.replace(',', '.'));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
