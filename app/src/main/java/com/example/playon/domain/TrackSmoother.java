package com.example.playon.domain;

import com.example.playon.model.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Menghaluskan jejak lari untuk tampilan peta saja (rata-rata bergerak). Jarak tetap dihitung dari
 * titik asli yang lolos filter, bukan dari hasil ini.
 */
public final class TrackSmoother {

    /** Jumlah titik di kiri dan kanan yang ikut dirata-rata. */
    public static final int DEFAULT_RADIUS = 2;

    private TrackSmoother() {
    }

    public static List<GeoPoint> smooth(List<GeoPoint> points) {
        return smooth(points, DEFAULT_RADIUS);
    }

    /** Titik pertama dan terakhir tidak digeser, supaya awal dan posisi sekarang tetap tepat. */
    public static List<GeoPoint> smooth(List<GeoPoint> points, int radius) {
        int n = points == null ? 0 : points.size();
        List<GeoPoint> out = new ArrayList<>(n);
        if (n == 0) {
            return out;
        }
        if (n < 3 || radius <= 0) {
            out.addAll(points);
            return out;
        }
        for (int i = 0; i < n; i++) {
            if (i == 0 || i == n - 1) {
                out.add(points.get(i));
                continue;
            }
            // Jendela simetris yang mengecil di dekat ujung, supaya ujung tidak tertarik ke dalam.
            int r = Math.min(radius, Math.min(i, n - 1 - i));
            double lat = 0;
            double lon = 0;
            for (int j = i - r; j <= i + r; j++) {
                lat += points.get(j).getLatitude();
                lon += points.get(j).getLongitude();
            }
            int count = 2 * r + 1;
            out.add(new GeoPoint(lat / count, lon / count));
        }
        return out;
    }
}
