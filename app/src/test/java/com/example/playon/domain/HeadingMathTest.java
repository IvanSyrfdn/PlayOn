package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HeadingMathTest {

    private static final double EPS = 1e-9;

    @Test
    public void normalize_negatifDanLebihDari360() {
        assertEquals(270, HeadingMath.normalize(-90), EPS);
        assertEquals(10, HeadingMath.normalize(370), EPS);
        assertEquals(0, HeadingMath.normalize(360), EPS);
    }

    @Test
    public void delta_lewatUtara() {
        assertEquals(20, HeadingMath.delta(350, 10), EPS);
        assertEquals(-20, HeadingMath.delta(10, 350), EPS);
        assertEquals(180, HeadingMath.delta(0, 180), EPS);
    }

    @Test
    public void smooth_350ke10_lewat0_bukan180() {
        assertEquals(0, HeadingMath.smooth(350, 10, 0.5), EPS);
        assertEquals(0, HeadingMath.smooth(10, 350, 0.5), EPS);
    }

    @Test
    public void smooth_alphaSatu_langsungKeTarget() {
        assertEquals(123, HeadingMath.smooth(10, 123, 1.0), EPS);
    }
}
