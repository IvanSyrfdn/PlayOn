package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import com.example.playon.model.GeoPoint;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class GeoUtilsPathTest {

    @Test
    public void sumsSegments() {
        GeoPoint a = new GeoPoint(-7.2820, 112.7951);
        GeoPoint b = new GeoPoint(-7.2830, 112.7951);
        GeoPoint c = new GeoPoint(-7.2830, 112.7961);
        double ab = GeoUtils.haversineM(-7.2820, 112.7951, -7.2830, 112.7951);
        double bc = GeoUtils.haversineM(-7.2830, 112.7951, -7.2830, 112.7961);
        assertEquals(ab + bc, GeoUtils.pathLengthM(Arrays.asList(a, b, c)), 1e-6);
    }

    @Test
    public void emptyOrSingleIsZero() {
        assertEquals(0, GeoUtils.pathLengthM(null), 0);
        assertEquals(0, GeoUtils.pathLengthM(Collections.emptyList()), 0);
        assertEquals(0, GeoUtils.pathLengthM(Collections.singletonList(new GeoPoint(1, 2))), 0);
    }
}
