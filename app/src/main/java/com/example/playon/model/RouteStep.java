package com.example.playon.model;

/** Satu instruksi belokan dari ORS, untuk navigasi suara (P2). */
public class RouteStep {
    public String instruction;      // teks instruksi dari ORS
    public double distanceM;        // panjang langkah ini
    public int type;                // kode jenis belokan ORS
    public int wayPointIndex;       // indeks titik di Route.points tempat langkah ini dimulai
    public String name;             // nama jalan dari ORS ("-" atau null kalau tanpa nama)
}
