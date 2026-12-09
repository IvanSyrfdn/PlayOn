package com.example.playon.domain;

import com.example.playon.model.GeoPoint;

import java.util.List;

/** Perhitungan geografis murni, tanpa class Android. */
public final class GeoUtils {

    /** Radius rata-rata bumi dalam meter. */
    public static final double EARTH_RADIUS_M = 6371000.0;

    private GeoUtils() {
    }

    /** Jarak great-circle antara dua koordinat (derajat), dalam meter. */
    public static double haversineM(double lat1, double lon1, double lat2, double lon2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLambda = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dPhi / 2) * Math.sin(dPhi / 2)
                + Math.cos(phi1) * Math.cos(phi2)
                * Math.sin(dLambda / 2) * Math.sin(dLambda / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_M * c;
    }

    /** Panjang garis yang melewati semua titik berurutan, dalam meter. */
    public static double pathLengthM(List<GeoPoint> points) {
        if (points == null) {
            return 0;
        }
        double sum = 0;
        for (int i = 1; i < points.size(); i++) {
            GeoPoint a = points.get(i - 1);
            GeoPoint b = points.get(i);
            sum += haversineM(a.getLatitude(), a.getLongitude(), b.getLatitude(), b.getLongitude());
        }
        return sum;
    }
}
