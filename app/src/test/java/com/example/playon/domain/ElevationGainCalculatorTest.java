package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ElevationGainCalculatorTest {

    @Test
    public void noiseBelowThresholdIsIgnored() {
        ElevationGainCalculator c = ElevationGainCalculator.forGps();
        for (int i = 0; i < 300; i++) {
            c.add(10 + (i % 2 == 0 ? 3 : -3));   // getaran ±3 m di sekitar 10 m
        }
        assertEquals(0, c.getGainM(), 1e-9);
    }

    @Test
    public void steadyClimbIsCounted() {
        ElevationGainCalculator c = ElevationGainCalculator.forBarometer();
        for (int i = 0; i <= 200; i++) {
            c.add(i * 0.1);   // naik 20 m
        }
        for (int i = 0; i < 200; i++) {
            c.add(20);        // biarkan penghalus menyusul
        }
        // Kenaikan dicatat per lompatan ≥ 2 m, jadi sisa kurang dari 2 m di puncak belum masuk.
        assertEquals(19, c.getGainM(), 1.01);
    }

    @Test
    public void descentDoesNotAddAndNextClimbCountsFromBottom() {
        ElevationGainCalculator c = new ElevationGainCalculator(2, 1.0);   // tanpa penghalusan
        c.add(100);
        c.add(110);   // +10
        c.add(95);    // turun, tidak dihitung
        c.add(101);   // +6 dari titik terendah
        assertEquals(16, c.getGainM(), 1e-9);
    }

    @Test
    public void smallStepsAccumulateOnceThresholdReached() {
        ElevationGainCalculator c = new ElevationGainCalculator(5, 1.0);
        c.add(0);
        c.add(2);
        c.add(4);
        assertEquals(0, c.getGainM(), 1e-9);
        c.add(6);
        assertEquals(6, c.getGainM(), 1e-9);
    }

    @Test
    public void resetBaselineSkipsJumpDuringPause() {
        ElevationGainCalculator c = new ElevationGainCalculator(2, 1.0);
        c.add(10);
        c.add(15);    // +5
        c.resetBaseline();
        c.add(40);    // naik lift saat pause: bukan kenaikan
        c.add(43);    // +3
        assertEquals(8, c.getGainM(), 1e-9);
    }

    @Test
    public void nanIsIgnored() {
        ElevationGainCalculator c = new ElevationGainCalculator(2, 1.0);
        c.add(0);
        c.add(Double.NaN);
        c.add(3);
        assertEquals(3, c.getGainM(), 1e-9);
    }
}
