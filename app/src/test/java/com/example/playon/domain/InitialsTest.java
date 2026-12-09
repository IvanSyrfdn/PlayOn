package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class InitialsTest {

    @Test
    public void duaKata_hurufPertamaDanTerakhir() {
        assertEquals("BS", Initials.of("Budi Santoso"));
    }

    @Test
    public void tigaKata_pakaiKataPertamaDanTerakhir() {
        assertEquals("AR", Initials.of("ahmad budi rahman"));
    }

    @Test
    public void satuKata_satuHuruf() {
        assertEquals("B", Initials.of("  budi "));
    }

    @Test
    public void kosongAtauNull_tandaTanya() {
        assertEquals("?", Initials.of(""));
        assertEquals("?", Initials.of("   "));
        assertEquals("?", Initials.of(null));
    }
}
