package com.example.playon.domain;

import com.example.playon.db.TrackPointEntity;
import com.example.playon.model.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Rekonstruksi lari yang terputus karena app dimatikan sistem (Task 17), hanya dari TrackPoint
 * yang sempat tersimpan. Jarak dan waktu dihitung per segmen, jadi jeda antar-segmen (pause)
 * tidak ikut terhitung.
 */
public final class RecoveredRun {

    public final double distanceM;
    public final int durationS;
    public final double elevGainM;
    /** Waktu titik terakhir, atau 0 kalau tidak ada titik. */
    public final long lastTs;
    /** Segmen terakhir yang terpakai, -1 kalau tidak ada titik. */
    public final int lastSegment;
    public final List<GeoPoint> track;

    private RecoveredRun(double distanceM, int durationS, double elevGainM, long lastTs,
                         int lastSegment, List<GeoPoint> track) {
        this.distanceM = distanceM;
        this.durationS = durationS;
        this.elevGainM = elevGainM;
        this.lastTs = lastTs;
        this.lastSegment = lastSegment;
        this.track = track;
    }

    /** @param points TrackPoint satu run, urut waktu */
    public static RecoveredRun of(List<TrackPointEntity> points) {
        double dist = 0;
        long durMs = 0;
        long lastTs = 0;
        int lastSegment = -1;
        List<GeoPoint> track = new ArrayList<>();
        ElevationGainCalculator elev = ElevationGainCalculator.forGps();
        TrackPointEntity prev = null;
        if (points != null) {
            for (TrackPointEntity p : points) {
                track.add(new GeoPoint(p.lat, p.lon));
                if (prev != null && prev.segment == p.segment) {
                    dist += GeoUtils.haversineM(prev.lat, prev.lon, p.lat, p.lon);
                    durMs += Math.max(0, p.ts - prev.ts);
                } else {
                    elev.resetBaseline();
                }
                if (!Double.isNaN(p.alt)) {
                    elev.add(p.alt);
                }
                lastTs = Math.max(lastTs, p.ts);
                lastSegment = Math.max(lastSegment, p.segment);
                prev = p;
            }
        }
        return new RecoveredRun(dist, (int) (durMs / 1000), elev.getGainM(), lastTs,
                lastSegment, track);
    }
}
