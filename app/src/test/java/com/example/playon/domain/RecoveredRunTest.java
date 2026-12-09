package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import com.example.playon.db.TrackPointEntity;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecoveredRunTest {

    private static final double M_PER_DEG = Math.toRadians(1) * GeoUtils.EARTH_RADIUS_M;

    private static TrackPointEntity pt(double northM, long ts, int segment) {
        TrackPointEntity p = new TrackPointEntity();
        p.lat = northM / M_PER_DEG;
        p.lon = 0;
        p.alt = Double.NaN;
        p.ts = ts;
        p.segment = segment;
        return p;
    }

    @Test
    public void empty() {
        RecoveredRun r = RecoveredRun.of(Collections.emptyList());
        assertEquals(0, r.distanceM, 0);
        assertEquals(0, r.durationS);
        assertEquals(-1, r.lastSegment);
        assertEquals(0, r.lastTs);
    }

    @Test
    public void sumsWithinSegmentsOnly() {
        List<TrackPointEntity> pts = new ArrayList<>();
        pts.add(pt(0, 0, 0));
        pts.add(pt(100, 30_000, 0));
        // Pause 5 menit, lanjut 50 m lebih jauh: celah tidak dihitung.
        pts.add(pt(150, 330_000, 1));
        pts.add(pt(250, 360_000, 1));
        RecoveredRun r = RecoveredRun.of(pts);
        assertEquals(200, r.distanceM, 0.5);
        assertEquals(60, r.durationS);
        assertEquals(1, r.lastSegment);
        assertEquals(360_000, r.lastTs);
        assertEquals(4, r.track.size());
    }

    @Test
    public void restoreIntoSession_continuesTotals() {
        List<TrackPointEntity> pts = new ArrayList<>();
        pts.add(pt(0, 0, 0));
        pts.add(pt(1000, 300_000, 0));
        RecoveredRun prev = RecoveredRun.of(pts);

        RunSession s = new RunSession(new RunSession.Config());
        s.restore(prev);
        s.start(1_000_000);
        assertEquals(1000, s.getDistanceM(), 0.5);
        assertEquals(300_000 + 10_000, s.getDurationMs(1_010_000));
        assertEquals(1, s.getSegment());
        assertEquals(2, s.getTrack().size());
    }
}
