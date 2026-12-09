package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PasswordHasherTest {

    @Test
    public void passwordBenar_lolosVerifikasi() {
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash("rahasia123", salt);
        assertTrue(PasswordHasher.verify("rahasia123", salt, hash));
    }

    @Test
    public void passwordSalah_gagalVerifikasi() {
        String salt = PasswordHasher.newSalt();
        String hash = PasswordHasher.hash("rahasia123", salt);
        assertFalse(PasswordHasher.verify("rahasia124", salt, hash));
    }

    @Test
    public void hashTidakSamaDenganPassword() {
        String salt = PasswordHasher.newSalt();
        assertNotEquals("rahasia123", PasswordHasher.hash("rahasia123", salt));
    }

    @Test
    public void saltBerbeda_hashBerbeda() {
        String s1 = PasswordHasher.newSalt();
        String s2 = PasswordHasher.newSalt();
        assertNotEquals(s1, s2);
        assertNotEquals(PasswordHasher.hash("sama", s1), PasswordHasher.hash("sama", s2));
    }

    @Test
    public void saltSama_hashDeterministik() {
        String salt = PasswordHasher.newSalt();
        assertEquals(PasswordHasher.hash("abc123", salt), PasswordHasher.hash("abc123", salt));
    }

    @Test
    public void nilaiNull_gagalTanpaCrash() {
        assertFalse(PasswordHasher.verify(null, PasswordHasher.newSalt(), "x"));
    }
}
