package com.example.playon.model;

/**
 * Rencana lari yang dipilih sebelum Start: rute (boleh null untuk lari bebas) dan target.
 * Diisi oleh Pilih Rute (Task 10) atau tombol Mulai Lari di Maps (Task 14).
 */
public class RunPlan {
    public Route route;             // null kalau lari bebas
    public double targetDistM;      // 0 kalau tanpa target jarak
    public int targetTimeS;         // 0 kalau tanpa target waktu

    public static RunPlan forRoute(Route route, double targetDistM, int targetTimeS) {
        RunPlan p = new RunPlan();
        p.route = route;
        p.targetDistM = targetDistM;
        p.targetTimeS = targetTimeS;
        return p;
    }

    public boolean hasRoute() {
        return route != null && route.points != null && route.points.size() >= 2;
    }
}
