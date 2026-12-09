package com.example.playon.data;

import com.example.playon.model.GeoPoint;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * Format kolom routes.pointsJson: [{"lat":-7.25,"lon":112.75}, ...].
 * Nama field ditulis jelas supaya tidak tertukar dengan urutan [lon, lat] milik ORS.
 */
public final class RouteJson {

    private static final Gson GSON = new Gson();
    private static final Type LIST_TYPE = new TypeToken<List<Point>>() { }.getType();

    private RouteJson() {
    }

    private static final class Point {
        double lat;
        double lon;

        Point(double lat, double lon) {
            this.lat = lat;
            this.lon = lon;
        }
    }

    public static String toJson(List<GeoPoint> points) {
        List<Point> list = new ArrayList<>();
        if (points != null) {
            for (GeoPoint p : points) {
                list.add(new Point(p.getLatitude(), p.getLongitude()));
            }
        }
        return GSON.toJson(list, LIST_TYPE);
    }

    public static List<GeoPoint> fromJson(String json) {
        List<GeoPoint> result = new ArrayList<>();
        if (json == null || json.isEmpty()) {
            return result;
        }
        List<Point> list = GSON.fromJson(json, LIST_TYPE);
        if (list != null) {
            for (Point p : list) {
                result.add(new GeoPoint(p.lat, p.lon));
            }
        }
        return result;
    }
}
