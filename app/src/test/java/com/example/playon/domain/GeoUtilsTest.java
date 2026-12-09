package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GeoUtilsTest {

    @Test
    public void haversine_0009DerajatLintang_sekitar1000m() {
        double d = GeoUtils.haversineM(-7.2575, 112.7521, -7.2485, 112.7521);
        assertEquals(1000.0, d, 5.0);
    }

    @Test
    public void haversine_titikSama_nol() {
        assertEquals(0.0, GeoUtils.haversineM(-7.2575, 112.7521, -7.2575, 112.7521), 1e-9);
    }
}
