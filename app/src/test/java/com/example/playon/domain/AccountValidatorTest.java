package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class AccountValidatorTest {

    @Test
    public void username_dinormalisasiHurufKecilTanpaSpasi() {
        assertEquals("budi.s", AccountValidator.normalizeUsername("  Budi.S "));
    }

    @Test
    public void username_valid() {
        assertNull(AccountValidator.validateUsername("budi_99"));
        assertNull(AccountValidator.validateUsername("Budi.Santoso"));
    }

    @Test
    public void username_terlaluPendekAtauPanjang() {
        assertNotNull(AccountValidator.validateUsername("ab"));
        assertNotNull(AccountValidator.validateUsername("abcdefghijklmnopqrstu"));   // 21
    }

    @Test
    public void username_karakterTerlarang() {
        assertNotNull(AccountValidator.validateUsername("budi santoso"));
        assertNotNull(AccountValidator.validateUsername("budi@mail"));
    }

    @Test
    public void password_minimalEnamKarakter() {
        assertNotNull(AccountValidator.validatePassword("12345"));
        assertNotNull(AccountValidator.validatePassword(null));
        assertNull(AccountValidator.validatePassword("123456"));
    }

    @Test
    public void nama_wajibDanMaksimal40() {
        assertNotNull(AccountValidator.validateName("   "));
        assertNotNull(AccountValidator.validateName("a".repeat(41)));
        assertNull(AccountValidator.validateName("Budi"));
    }
}
