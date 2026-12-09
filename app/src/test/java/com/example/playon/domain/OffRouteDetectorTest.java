package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.playon.domain.OffRouteDetector.Event;

import org.junit.Test;

public class OffRouteDetectorTest {

    @Test
    public void briefDetour_noAlert() {
        OffRouteDetector d = new OffRouteDetector();
        assertEquals(Event.NONE, d.update(50, 0));
        assertEquals(Event.NONE, d.update(50, 9_000));
        assertEquals(Event.NONE, d.update(30, 9_500));   // kembali dalam 40 m: hitungan ulang
        assertEquals(Event.NONE, d.update(50, 12_000));
        assertEquals(Event.NONE, d.update(50, 21_000));
        assertFalse(d.isOffRoute());
    }

    @Test
    public void alertAfterTenSecondsBeyond40m() {
        OffRouteDetector d = new OffRouteDetector();
        d.update(45, 0);
        assertEquals(Event.LEFT_ROUTE, d.update(45, 10_000));
        assertTrue(d.isOffRoute());
    }

    @Test
    public void exactly40m_notOff() {
        OffRouteDetector d = new OffRouteDetector();
        d.update(40, 0);
        assertEquals(Event.NONE, d.update(40, 20_000));
    }

    @Test
    public void repeatEvery30Seconds() {
        OffRouteDetector d = new OffRouteDetector();
        d.update(60, 0);
        d.update(60, 10_000);
        assertEquals(Event.NONE, d.update(60, 39_000));
        assertEquals(Event.STILL_OFF, d.update(60, 40_000));
        assertEquals(Event.NONE, d.update(60, 50_000));
        assertEquals(Event.STILL_OFF, d.update(60, 70_000));
    }

    @Test
    public void hysteresis_backOnlyBelow25m() {
        OffRouteDetector d = new OffRouteDetector();
        d.update(60, 0);
        d.update(60, 10_000);
        assertEquals(Event.NONE, d.update(30, 11_000));   // 25–40 m: masih keluar rute
        assertTrue(d.isOffRoute());
        assertEquals(Event.BACK_ON_ROUTE, d.update(20, 12_000));
        assertFalse(d.isOffRoute());
    }

    @Test
    public void pause_restartsDelay() {
        OffRouteDetector d = new OffRouteDetector();
        d.update(60, 0);
        d.onPause();
        assertEquals(Event.NONE, d.update(60, 10_000));
        assertEquals(Event.LEFT_ROUTE, d.update(60, 20_000));
    }

    @Test
    public void nan_ignored() {
        assertEquals(Event.NONE, new OffRouteDetector().update(Double.NaN, 0));
    }
}
