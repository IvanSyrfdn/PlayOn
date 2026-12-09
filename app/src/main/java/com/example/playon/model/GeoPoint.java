package com.example.playon.model;

/**
 * Satu titik koordinat (lat, lon). Class sendiri, bukan milik library peta, supaya model dan
 * domain tidak bergantung pada osmdroid atau MapLibre dan bisa dites tanpa Android.
 */
public final class GeoPoint {

    private final double latitude;
    private final double longitude;

    public GeoPoint(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof GeoPoint)) {
            return false;
        }
        GeoPoint p = (GeoPoint) o;
        return Double.compare(latitude, p.latitude) == 0
                && Double.compare(longitude, p.longitude) == 0;
    }

    @Override
    public int hashCode() {
        long a = Double.doubleToLongBits(latitude);
        long b = Double.doubleToLongBits(longitude);
        return 31 * (int) (a ^ (a >>> 32)) + (int) (b ^ (b >>> 32));
    }

    @Override
    public String toString() {
        return "GeoPoint(" + latitude + ", " + longitude + ")";
    }
}
