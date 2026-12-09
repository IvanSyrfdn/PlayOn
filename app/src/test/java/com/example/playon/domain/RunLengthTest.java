package com.example.playon.domain;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RunLengthTest {

    @Test
    public void disimpan_butuhJarakDanWaktuMinimal() {
        assertTrue(RunLength.canSave(250, 300));
        assertTrue(RunLength.canSave(3000, 1200));
    }

    @Test
    public void terlaluPendek_jarakKurang() {
        assertFalse(RunLength.canSave(249, 900));
        assertFalse(RunLength.canSave(0, 3600));
    }

    @Test
    public void terlaluPendek_waktuKurang() {
        assertFalse(RunLength.canSave(1200, 299));
    }

    @Test
    public void streak_jarakAtauWaktu() {
        assertTrue(RunLength.countsForStreak(1000, 360));
        assertTrue(RunLength.countsForStreak(400, 600));
        assertFalse(RunLength.countsForStreak(999, 599));
    }

    @Test
    public void tersimpanTapiBelumStreak() {
        assertTrue(RunLength.canSave(600, 400));
        assertFalse(RunLength.countsForStreak(600, 400));
    }
}
