package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.playon.model.ValidationResult;

import org.junit.Test;

public class RunValidatorTest {

    private static void assertInvalid(double distM, int timeS) {
        ValidationResult r = RunValidator.validate(distM, timeS);
        assertFalse("seharusnya invalid: " + distM + " m, " + timeS + " s", r.valid);
        assertNotNull("invalid harus punya pesan", r.message);
    }

    private static void assertValidNoWarning(double distM, int timeS) {
        ValidationResult r = RunValidator.validate(distM, timeS);
        assertTrue("seharusnya valid: " + distM + " m, " + timeS + " s", r.valid);
        assertNull("tidak boleh ada peringatan", r.warning);
    }

    private static void assertValidWithWarning(double distM, int timeS) {
        ValidationResult r = RunValidator.validate(distM, timeS);
        assertTrue("seharusnya valid: " + distM + " m, " + timeS + " s", r.valid);
        assertNotNull("harus ada peringatan", r.warning);
    }

    // --- Jarak ---

    @Test
    public void jarakNol_invalid() {
        assertInvalid(0, 600);
    }

    @Test
    public void jarakDibawahSetengahKm_invalid() {
        assertInvalid(499, 0);
    }

    @Test
    public void jarakTepatSetengahKm_valid() {
        assertValidNoWarning(500, 0);
    }

    @Test
    public void jarakTepat42koma2km_valid() {
        assertValidNoWarning(42200, 0);
    }

    @Test
    public void jarakLebihDari42koma2km_invalid() {
        assertInvalid(42201, 0);
        assertInvalid(43000, 20000);
    }

    // --- Waktu opsional ---

    @Test
    public void waktuNegatif_invalid() {
        assertInvalid(5000, -1);
    }

    @Test
    public void waktuNol_validTanpaTargetPace() {
        assertValidNoWarning(5000, 0);
    }

    // --- Batas rekor dunia per jarak ---

    @Test
    public void limaKm_tepatBatas2menit30_validDenganPeringatan() {
        assertValidWithWarning(5000, 750);   // 2:30
    }

    @Test
    public void limaKm_lebihCepatDari2menit30_invalid() {
        assertInvalid(5000, 749);
        assertInvalid(5000, 300);            // 1:00
    }

    @Test
    public void sepuluhKm_batas2menit35() {
        assertInvalid(10000, 1549);          // < 2:35
        assertValidWithWarning(10000, 1550); // 2:35
    }

    @Test
    public void setengahMaraton_batas2menit40() {
        assertInvalid(21100, 3375);          // < 2:40
        assertValidWithWarning(21100, 3376);
    }

    @Test
    public void maraton_batas2menit50() {
        assertInvalid(42195, 7173);          // < 2:50
        assertValidWithWarning(42195, 7174);
    }

    @Test
    public void batasPerJarak() {
        assertEquals(150, RunValidator.fastestPaceSecPerKm(5000), 0);
        assertEquals(155, RunValidator.fastestPaceSecPerKm(5001), 0);
        assertEquals(155, RunValidator.fastestPaceSecPerKm(10000), 0);
        assertEquals(160, RunValidator.fastestPaceSecPerKm(21100), 0);
        assertEquals(170, RunValidator.fastestPaceSecPerKm(21101), 0);
    }

    // --- Peringatan atlet elite ---

    @Test
    public void paceDibawah3menit30_validDenganPeringatan() {
        assertValidWithWarning(5000, 1000);  // 3:20
    }

    @Test
    public void paceTepat3menit30_validTanpaPeringatan() {
        assertValidNoWarning(5000, 1050);    // 3:30
    }

    // --- Terlalu lambat ---

    @Test
    public void paceTepat15menit_valid() {
        assertValidNoWarning(5000, 4500);
    }

    @Test
    public void paceLebihLambatDari15menit_invalid() {
        assertInvalid(5000, 4501);
        assertInvalid(5000, 18000);          // 60:00
    }

    @Test
    public void lima_km_30menit_valid() {
        assertValidNoWarning(5000, 1800);
    }
}
