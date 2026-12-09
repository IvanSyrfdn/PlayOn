package com.example.playon.data.ors;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Bagian GeoJSON ORS yang dipakai. Koordinat geometry berurutan [lon, lat]. */
public class OrsResponse {

    public List<Feature> features;

    public static class Feature {
        public Geometry geometry;
        public Properties properties;
    }

    public static class Geometry {
        /** Setiap titik [lon, lat] (atau [lon, lat, alt]). */
        public List<List<Double>> coordinates;
    }

    public static class Properties {
        public Summary summary;
        public List<Segment> segments;
    }

    public static class Summary {
        public double distance;
        public double duration;
    }

    public static class Segment {
        public List<Step> steps;
    }

    public static class Step {
        public double distance;
        public int type;
        public String instruction;
        public String name;
        @SerializedName("way_points")
        public List<Integer> wayPoints;
    }
}
