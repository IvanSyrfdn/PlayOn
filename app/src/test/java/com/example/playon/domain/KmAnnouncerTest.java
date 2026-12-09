package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class KmAnnouncerTest {

    @Test
    public void announcesEachKmOnce() {
        KmAnnouncer a = new KmAnnouncer(Double.NaN);
        assertNull(a.onProgress(999, 350));
        KmAnnouncer.Split s = a.onProgress(1000, 360);
        assertNotNull(s);
        assertEquals(1, s.km);
        assertEquals(360, s.splitS);
        assertEquals(0, s.deviationS);
        assertNull(a.onProgress(1500, 540));
        KmAnnouncer.Split s2 = a.onProgress(2004, 700);
        assertEquals(2, s2.km);
        assertEquals(340, s2.splitS);
        assertEquals(700, s2.totalS);
    }

    @Test
    public void jumpOverSeveralKm_announcesLastWithAverageSplit() {
        KmAnnouncer a = new KmAnnouncer(0);
        KmAnnouncer.Split s = a.onProgress(3100, 1200);
        assertEquals(3, s.km);
        assertEquals(400, s.splitS);
    }

    @Test
    public void slowerThanTarget_positiveDeviation() {
        KmAnnouncer a = new KmAnnouncer(360);          // target 6:00
        KmAnnouncer.Split s = a.onProgress(1000, 380);  // 6:20
        assertEquals(20, s.deviationS);
    }

    @Test
    public void fasterThanTarget_negativeDeviation() {
        KmAnnouncer a = new KmAnnouncer(360);
        assertEquals(-30, a.onProgress(1000, 330).deviationS);
    }

    @Test
    public void withinTolerance_zero() {
        KmAnnouncer a = new KmAnnouncer(360);
        assertEquals(0, a.onProgress(1000, 370).deviationS);
    }
}
