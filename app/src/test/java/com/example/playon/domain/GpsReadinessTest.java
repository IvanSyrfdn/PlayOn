package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GpsReadinessTest {

    @Test
    public void readyWhenAccuracyGoodEnough() {
        GpsReadiness g = new GpsReadiness();
        g.startWaiting(0);
        g.onFix(35f, 1000);
        assertFalse(g.isReady(1000));
        g.onFix(20f, 2000);
        assertTrue(g.isReady(2000));
    }

    @Test
    public void staleFixIsNotReady() {
        GpsReadiness g = new GpsReadiness();
        g.onFix(5f, 0);
        assertFalse(g.isReady(GpsReadiness.MAX_FIX_AGE_MS + 1));
    }

    @Test
    public void canStartAnywayAfterThirtySeconds() {
        GpsReadiness g = new GpsReadiness();
        g.startWaiting(1000);
        assertFalse(g.canStartAnyway(30_999));
        assertEquals(1, g.msUntilCanStartAnyway(30_999));
        assertTrue(g.canStartAnyway(31_000));
        assertEquals(0, g.msUntilCanStartAnyway(40_000));
    }

    @Test
    public void startWaitingOnlyCountsFromFirstCall() {
        GpsReadiness g = new GpsReadiness();
        g.startWaiting(0);
        g.startWaiting(20_000);
        assertTrue(g.canStartAnyway(30_000));
    }
}
