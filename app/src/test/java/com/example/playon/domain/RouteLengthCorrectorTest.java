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
    public void maxThreeRetries_thenBestWins() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        assertTrue(c.onResult(7000));
        assertTrue(c.onResult(6200));      // terbaik: indeks 1
        assertTrue(c.onResult(3500));
        assertFalse(c.onResult(6400));     // percobaan ke-4: berhenti
        assertEquals(3, c.retries());
        assertEquals(1, c.bestAttempt());
    }

    @Test
    public void extremeResult_factorClamped() {
        RouteLengthCorrector c = new RouteLengthCorrector(5000);
        c.onResult(500);
        assertEquals(10000, c.requestM(), 1e-6);
    }
}
