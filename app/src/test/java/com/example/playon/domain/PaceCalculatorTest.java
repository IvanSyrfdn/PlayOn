package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PaceCalculatorTest {

    @Test
    public void targetPace_5kmDalam30menit_360detikPerKm() {
        assertEquals(360.0, PaceCalculator.targetPaceSecPerKm(5000, 1800), 1e-9);
    }

    @Test
    public void targetPace_waktuNol_tidakAdaPace() {
        assertEquals("--:--", PaceCalculator.format(PaceCalculator.targetPaceSecPerKm(10, 0)));
    }

    @Test
    public void format_360_jadi6titik00() {
        assertEquals("6:00", PaceCalculator.format(360));
    }

    @Test
    public void format_detikSatuDigit_tetapDuaDigit() {
        assertEquals("5:05", PaceCalculator.format(305));
    }

    @Test
    public void format_pembulatanTidakMenghasilkan60Detik() {
        assertEquals("6:00", PaceCalculator.format(359.6));
    }
}
