package com.example.playon.data.ors;

import com.google.gson.annotations.SerializedName;

import java.util.Collections;
import java.util.List;

/**
 * Body request ORS. Perhatikan urutan koordinat ORS: [lon, lat]. Objek ini hanya dibuat di
 * RouteRepository.
 */
public class OrsRequest {

    List<double[]> coordinates;
    Options options;
    boolean instructions = true;
    boolean elevation = false;
    /** Bahasa instruksi belokan (P2). Null = bawaan ORS (Inggris); tidak dikirim kalau null. */
    String language;

    static class Options {
        @SerializedName("round_trip")
        RoundTrip roundTrip;
    }

    static class RoundTrip {
        double length;
        int points;
        int seed;
    }

    /** Rute loop mulai dan selesai di (lon, lat). */
    public static OrsRequest roundTrip(double lon, double lat, double lengthM, int points, int seed) {
        OrsRequest r = new OrsRequest();
        r.coordinates = Collections.singletonList(new double[]{lon, lat});
        r.options = new Options();
        r.options.roundTrip = new RoundTrip();
        r.options.roundTrip.length = lengthM;
        r.options.roundTrip.points = points;
        r.options.roundTrip.seed = seed;
        return r;
    }

    /** Minta instruksi belokan dalam bahasa ini, misalnya "id". */
    public OrsRequest withLanguage(String code) {
        language = code;
        return this;
    }

    public List<double[]> coordinates() {
        return coordinates;
    }
}
