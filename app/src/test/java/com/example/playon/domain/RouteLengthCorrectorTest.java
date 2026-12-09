package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RouteLengthCorrectorTest {

    @Test
    public void withinFifteenPercent_noRetry() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        assertFalse(c.onResult(5700));
        assertEquals(0, c.bestAttempt());
        assertTrue(RouteLengthCorrector.withinTolerance(5000, 4250));
        assertFalse(RouteLengthCorrector.withinTolerance(5000, 4200));
    }

    @Test
    public void tooLong_requestsShorter() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        assertTrue(c.onResult(6500));
        assertEquals(5000 * 5000 / 6500.0, c.requestM(), 1e-6);
    }

    @Test
    public void tooShort_requestsLonger() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        assertTrue(c.onResult(4000));
        assertEquals(6250, c.requestM(), 1e-6);
    }

    @Test
    public void correctionCompounds() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        c.onResult(6500);                  // minta 3846
        assertTrue(c.onResult(6000));      // masih kepanjangan: 3846 * 5000/6000
        assertEquals(5000 * 5000 / 6500.0 * 5000 / 6000.0, c.requestM(), 1e-6);
    }

    @Test
    public void threeRetries_thenOtherSeed_thenBestWins() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        assertTrue(c.onResult(7000));
        assertFalse(c.changeSeed());
        assertTrue(c.onResult(6200));      // terbaik: indeks 1
        assertTrue(c.onResult(3500));
        assertTrue(c.onResult(6400));      // 3 kali ulang habis: coba seed lain
        assertTrue(c.changeSeed());
        assertEquals(2, c.seeds());
        assertEquals(0, c.retries());
        assertTrue(c.onResult(6300));
        assertFalse(c.changeSeed());
        assertTrue(c.onResult(6300));
        assertTrue(c.onResult(6300));
        assertFalse(c.onResult(6300));     // seed kedua juga habis: berhenti
        assertEquals(1, c.bestAttempt());
    }

    @Test
    public void otherSeed_startsFromBestRatio() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        c.onResult(7000);                  // minta 5000, dapat 7000
        double second = c.requestM();
        c.onResult(7000);
        c.onResult(7000);
        c.onResult(7000);
        assertTrue(c.changeSeed());
        // Terbaik tetap percobaan pertama (sama jauhnya): 5000 * 5000/7000.
        assertEquals(5000 * 5000 / 7000.0, c.requestM(), 1e-6);
        assertEquals(second, c.requestM(), 1e-6);
    }

    @Test
    public void bracketed_interpolatesInsteadOfOscillating() {
        // Data asli di ITS: target 3,6 km, minta 3,6 km dapat 7,1 km.
        RouteLengthCorrector c = new RouteLengthCorrector(3600);
        assertTrue(c.onResult(7100));
        double r1 = c.requestM();
        assertEquals(3600 * 3600 / 7100.0, r1, 1e-6);
        assertTrue(c.onResult(2300));      // kependekan: sekarang ada batas bawah dan atas
        double t = (3600 - 2300) / (7100.0 - 2300);
        assertEquals(r1 + t * (3600 - r1), c.requestM(), 1e-6);
        assertTrue(c.requestM() > r1 && c.requestM() < 3600);
    }

    @Test
    public void sameRequestAgain_switchesSeedEarly() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        assertTrue(c.onResult(2500));      // minta 5000 → 10000
        assertEquals(10000, c.requestM(), 1e-6);
        assertTrue(c.onResult(7500));      // interpolasi → 7500
        assertEquals(7500, c.requestM(), 1e-6);
        assertFalse(c.changeSeed());
        // Hasil 7500 lagi: interpolasi meminta 7500 lagi, rute yang sama. Pindah seed saja.
        assertTrue(c.onResult(7500));
        assertTrue(c.changeSeed());
        assertEquals(2, c.seeds());
    }

    @Test
    public void withinTolerance_afterRetry_stops() {
        RouteLengthCorrector c = new RouteLengthCorrector(3600);
        assertTrue(c.onResult(7100));
        assertFalse(c.onResult(3500));
        assertEquals(1, c.bestAttempt());
    }

    @Test
    public void extremeResult_factorClamped() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        c.onResult(500);
        assertEquals(10000, c.requestM(), 1e-6);
    }
}
