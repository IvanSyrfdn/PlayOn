package com.example.playon.domain;

import com.example.playon.db.TrackPointEntity;
import com.example.playon.model.Split;

import java.util.ArrayList;
import java.util.List;

/**
 * Menghitung pace per km dari TrackPoint. Hanya km yang penuh yang dihasilkan.
 * Jarak dan waktu di antara dua segmen (saat pause) tidak dihitung.
 */
public final class SplitCalculator {

    private static final double KM = 1000.0;

    private SplitCalculator() {
    }

    /**
     * @param points TrackPoint urut waktu (ts dalam epoch millis)
     * @return satu Split untuk setiap km penuh; km terakhir yang belum penuh tidak ikut
     */
    public static List<Split> splits(List<TrackPointEntity> points) {
        List<Split> result = new ArrayList<>();
        if (points == null || points.size() < 2) {
            return result;
        }

        double cumM = 0;          // jarak bergerak kumulatif
        double cumS = 0;          // waktu bergerak kumulatif (detik), tanpa celah antar-segmen
        double lastBoundaryS = 0; // waktu bergerak saat km sebelumnya selesai
        int nextKm = 1;

        for (int i = 1; i < points.size(); i++) {
            TrackPointEntity a = points.get(i - 1);
            TrackPointEntity b = points.get(i);
            if (a.segment != b.segment) {
                continue;   // celah pause: lewati jarak dan waktunya
            }
            double segM = GeoUtils.haversineM(a.lat, a.lon, b.lat, b.lon);
            double segS = Math.max(0, (b.ts - a.ts) / 1000.0);
            if (segM <= 0) {
                cumS += segS;   // diam di dalam segmen tetap memakan waktu
                continue;
            }
            double segEndM = cumM + segM;

            // Satu pasangan titik bisa melewati lebih dari satu batas km.
            while (segEndM >= nextKm * KM) {
                // Interpolasi linear waktu saat jarak tepat di batas km.
                double fraction = (nextKm * KM - cumM) / segM;
                double boundaryS = cumS + fraction * segS;
                double durS = boundaryS - lastBoundaryS;

                Split s = new Split();
                s.km = nextKm;
                s.durationS = (int) Math.round(durS);
                s.paceSecPerKm = durS;  // durasi untuk tepat 1 km = pace per km
                result.add(s);

                lastBoundaryS = boundaryS;
                nextKm++;
            }
            cumM = segEndM;
            cumS += segS;
        }
        return result;
    }
}
