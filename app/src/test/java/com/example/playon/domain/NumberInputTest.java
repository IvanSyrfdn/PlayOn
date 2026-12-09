package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NumberInputTest {

    @Test
    public void acceptsCommaAndDot() {
        assertEquals(5.5, NumberInput.parseDecimal("5,5", 0), 1e-9);
        assertEquals(5.5, NumberInput.parseDecimal("5.5", 0), 1e-9);
        assertEquals(10, NumberInput.parseDecimal(" 10 ", 0), 1e-9);
        assertEquals(0.5, NumberInput.parseDecimal(",5", 0), 1e-9);
    }

    @Test
    public void emptyGivesDefault() {
        assertEquals(0, NumberInput.parseDecimal("", 0), 1e-9);
        assertEquals(0, NumberInput.parseDecimal("   ", 0), 1e-9);
        assertTrue(Double.isNaN(NumberInput.parseDecimal(null, Double.NaN)));
    }

    @Test
    public void garbageIsNaN() {
        assertTrue(Double.isNaN(NumberInput.parseDecimal("abc", 0)));
        assertTrue(Double.isNaN(NumberInput.parseDecimal("5,5,5", 0)));
        assertTrue(Double.isNaN(NumberInput.parseDecimal(".", 0)));
        assertTrue(Double.isNaN(NumberInput.parseDecimal("-3", 0)));
    }
}
