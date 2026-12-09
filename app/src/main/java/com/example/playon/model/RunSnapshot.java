package com.example.playon.model;

/**
 * Kondisi lari saat ini, dikirim service ke layar Record tiap update.
 * Sengaja tanpa class Android (misalnya Location) supaya bisa dibuat oleh RunSession di domain.
 */
public class RunSnapshot {
    public double distanceM;
    public int durationS;               // tanpa waktu pause
    public double currentPaceSecPerKm;  // NaN kalau belum bisa dihitung
    public double avgPaceSecPerKm;      // NaN kalau belum bisa dihitung
    public int steps;                   // -1 kalau Step Counter tidak ada atau dimatikan
    public int cadenceSpm;              // langkah per menit, -1 kalau tidak ada
    public double elevGainM;
    public boolean paused;
    public int segment;                 // jumlah jeda sejauh ini (nomor segmen TrackPoint)
    public boolean autoPaused;          // true kalau pause karena auto-pause (lanjut sendiri saat bergerak)
    public boolean offRoute;            // true kalau sedang keluar dari garis rute
    public boolean gpsReady;            // true kalau akurasi GPS sudah cukup untuk Start

    // Posisi terakhir yang lolos filter
    public boolean hasLocation;
    public double lat;
    public double lon;
    public float accuracyM;
}
