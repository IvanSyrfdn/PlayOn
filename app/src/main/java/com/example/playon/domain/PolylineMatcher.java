package com.example.playon.domain;

import com.example.playon.model.GeoPoint;

import java.util.List;

/**
 * Jarak titik ke garis rute dan posisinya di sepanjang rute (plan master bagian 10: keluar rute
 * dan navigasi suara). Tiap segmen diproyeksikan secara lokal (equirectangular di sekitar titik),
 * cukup akurat untuk jarak puluhan sampai ratusan meter.
 */
public final class PolylineMatcher {

    /** Hasil pencocokan satu titik ke rute. */
    public static final class Match {
        /** Jarak tegak lurus ke rute, meter. */
        public final double distanceM;
        /** Jarak dari awal rute ke titik proyeksi, meter. */
        public final double alongM;
        /** Indeks titik awal segmen terdekat. */
        public final int segment;

        Match(double distanceM, double alongM, int segment) {
            this.distanceM = distanceM;
            this.alongM = alongM;
            this.segment = segment;
        }
    }

    private final double[] lat;
    private final double[] lon;
    /** cumulative[i] = jarak dari titik 0 ke titik i di sepanjang rute. */
    private final double[] cumulative;

    public PolylineMatcher(List<GeoPoint> points) {
        int n = points == null ? 0 : points.size();
        lat = new double[n];
        lon = new double[n];
        cumulative = new double[n];
        for (int i = 0; i < n; i++) {
            lat[i] = points.get(i).getLatitude();
            lon[i] = points.get(i).getLongitude();
            if (i > 0) {
                cumulative[i] = cumulative[i - 1]
                        + GeoUtils.haversineM(lat[i - 1], lon[i - 1], lat[i], lon[i]);
            }
        }
    }

    public boolean isEmpty() {
        return lat.length < 2;
    }

    public double lengthM() {
        return lat.length == 0 ? 0 : cumulative[lat.length - 1];
    }

    /** Jarak dari awal rute ke titik ke-{@code index}. */
    public double alongAt(int index) {
        if (lat.length == 0) {
            return 0;
        }
        return cumulative[Math.max(0, Math.min(index, lat.length - 1))];
    }

    /** Titik terdekat di seluruh rute, atau null kalau rute kurang dari 2 titik. */
    public Match match(double pLat, double pLon) {
        return match(pLat, pLon, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    /**
     * Titik terdekat, hanya di segmen yang beririsan dengan [{@code minAlongM}, {@code maxAlongM}].
     * Dipakai navigasi supaya rute loop (awal = akhir) tidak melompat ke ujung lain.
     */
    public Match match(double pLat, double pLon, double minAlongM, double maxAlongM) {
        if (isEmpty()) {
            return null;
        }
        double cos = Math.cos(Math.toRadians(pLat));
        double mPerDegLat = Math.toRadians(1) * GeoUtils.EARTH_RADIUS_M;
        double mPerDegLon = mPerDegLat * cos;

        double best = Double.POSITIVE_INFINITY;
        double bestAlong = 0;
        int bestSeg = -1;
        for (int i = 0; i < lat.length - 1; i++) {
            if (cumulative[i + 1] < minAlongM || cumulative[i] > maxAlongM) {
                continue;
            }
            // Koordinat lokal dalam meter, titik p di (0, 0).
            double ax = (lon[i] - pLon) * mPerDegLon;
            double ay = (lat[i] - pLat) * mPerDegLat;
            double bx = (lon[i + 1] - pLon) * mPerDegLon;
            double by = (lat[i + 1] - pLat) * mPerDegLat;
            double dx = bx - ax;
            double dy = by - ay;
            double len2 = dx * dx + dy * dy;
            double t = len2 == 0 ? 0 : -(ax * dx + ay * dy) / len2;
            t = Math.max(0, Math.min(1, t));
            double cx = ax + t * dx;
            double cy = ay + t * dy;
            double d = Math.sqrt(cx * cx + cy * cy);
            if (d < best) {
                best = d;
                bestSeg = i;
                bestAlong = cumulative[i] + t * (cumulative[i + 1] - cumulative[i]);
            }
        }
        if (bestSeg < 0) {
            return match(pLat, pLon);   // jendela tidak mengenai segmen mana pun
        }
        return new Match(best, bestAlong, bestSeg);
    }
}
