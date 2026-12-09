package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.playon.model.GeoPoint;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PolylineMatcherTest {

    /** 0,0001° lintang ≈ 11,12 m. */
    private static final double M_PER_DEG = Math.toRadians(1) * GeoUtils.EARTH_RADIUS_M;

    private static GeoPoint p(double lat, double lon) {
        return new GeoPoint(lat, lon);
    }

    /** Garis lurus ke utara sepanjang ~1 km dari (0, 0). */
    private static final List<GeoPoint> NORTH = Arrays.asList(
            p(0, 0), p(1000 / M_PER_DEG, 0));

    @Test
    public void pointOnLine_zeroDistance() {
        PolylineMatcher m = new PolylineMatcher(NORTH);
        PolylineMatcher.Match r = m.match(500 / M_PER_DEG, 0);
        assertEquals(0, r.distanceM, 0.5);
        assertEquals(500, r.alongM, 1);
    }

    @Test
    public void pointBesideLine_perpendicularDistance() {
        PolylineMatcher m = new PolylineMatcher(NORTH);
        PolylineMatcher.Match r = m.match(300 / M_PER_DEG, 50 / M_PER_DEG);
        assertEquals(50, r.distanceM, 0.5);
        assertEquals(300, r.alongM, 1);
    }

    @Test
    public void pointBeyondEnd_distanceToEndpoint() {
        PolylineMatcher m = new PolylineMatcher(NORTH);
        PolylineMatcher.Match r = m.match(1030 / M_PER_DEG, 40 / M_PER_DEG);
        assertEquals(50, r.distanceM, 0.5);     // 30-40-50
        assertEquals(1000, r.alongM, 1);
    }

    @Test
    public void lShape_nearestSegment() {
        // Utara 200 m, lalu timur 200 m.
        double n = 200 / M_PER_DEG;
        List<GeoPoint> line = Arrays.asList(p(0, 0), p(n, 0), p(n, 200 / M_PER_DEG));
        PolylineMatcher m = new PolylineMatcher(line);
        PolylineMatcher.Match r = m.match(n + 20 / M_PER_DEG, 100 / M_PER_DEG);
        assertEquals(1, r.segment);
        assertEquals(20, r.distanceM, 0.5);
        assertEquals(300, r.alongM, 1);
        assertEquals(400, m.lengthM(), 1);
    }

    @Test
    public void window_keepsProgressOnLoop() {
        // Loop: utara 100 m, timur 100 m, selatan 100 m, barat 100 m kembali ke awal.
        double d = 100 / M_PER_DEG;
        List<GeoPoint> loop = Arrays.asList(p(0, 0), p(d, 0), p(d, d), p(0, d), p(0, 0));
        PolylineMatcher m = new PolylineMatcher(loop);
        // Dekat titik awal: tanpa jendela bisa cocok ke awal (0 m).
        PolylineMatcher.Match early = m.match(1 / M_PER_DEG, 1 / M_PER_DEG, 0, 50);
        assertTrue(early.alongM < 50);
        // Dengan jendela di akhir loop, titik yang sama cocok ke ujung (≈ 400 m).
        PolylineMatcher.Match late = m.match(1 / M_PER_DEG, 1 / M_PER_DEG, 350, 450);
        assertTrue(late.alongM > 350);
    }

    @Test
    public void tooShort_noMatch() {
        assertNull(new PolylineMatcher(Collections.singletonList(p(0, 0))).match(0, 0));
        assertNull(new PolylineMatcher(null).match(0, 0));
    }
}
