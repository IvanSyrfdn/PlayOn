package com.example.playon.domain;

import com.example.playon.model.RouteStep;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nama rute otomatis dari nama jalan di instruksi ORS (Task 18): dua jalan yang paling panjang
 * dilalui, misalnya "Jalan Raya Darmo – Jalan Diponegoro". Null kalau tidak ada nama jalan.
 */
public final class RouteNamer {

    /** Jalan yang hanya dilalui sependek ini tidak dipakai sebagai nama kedua. */
    public static final double MIN_SECOND_SHARE = 0.15;
    public static final int MAX_LENGTH = 40;
    private static final String SEPARATOR = " – ";

    private RouteNamer() {
    }

    public static String name(List<RouteStep> steps) {
        if (steps == null || steps.isEmpty()) {
            return null;
        }
        Map<String, Double> byName = new LinkedHashMap<>();
        double total = 0;
        for (RouteStep s : steps) {
            total += Math.max(0, s.distanceM);
            String n = clean(s.name);
            if (n != null) {
                Double prev = byName.get(n);
                byName.put(n, (prev == null ? 0 : prev) + Math.max(0, s.distanceM));
            }
        }
        if (byName.isEmpty()) {
            return null;
        }
        List<Map.Entry<String, Double>> sorted = new ArrayList<>(byName.entrySet());
        // Urut dari terpanjang; nama yang muncul lebih dulu menang kalau sama panjang.
        sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        String first = sorted.get(0).getKey();
        if (sorted.size() > 1 && total > 0
                && sorted.get(1).getValue() / total >= MIN_SECOND_SHARE) {
            String both = first + SEPARATOR + sorted.get(1).getKey();
            if (both.length() <= MAX_LENGTH) {
                return both;
            }
        }
        return first.length() <= MAX_LENGTH ? first : first.substring(0, MAX_LENGTH).trim();
    }

    private static String clean(String name) {
        if (name == null) {
            return null;
        }
        String n = name.trim();
        return n.isEmpty() || "-".equals(n) ? null : n;
    }
}
