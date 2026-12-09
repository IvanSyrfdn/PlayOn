package com.example.playon.model;

import java.util.ArrayList;
import java.util.List;

/** Rute, baik hasil ORS maupun rute tersimpan di tabel routes. */
public class Route {
    public long id;                 // id di tabel routes, 0 kalau belum disimpan
    public String name;             // null kalau belum diberi nama
    public List<GeoPoint> points = new ArrayList<>();   // urutan titik rute di peta
    public double distanceM;        // panjang rute asli
    public boolean saved;           // true kalau ada di "Saved"
    public int seed;                // seed ORS yang dipakai, untuk "Rute lain"
    public List<RouteStep> steps = new ArrayList<>();   // instruksi belokan (P2), boleh kosong
}
