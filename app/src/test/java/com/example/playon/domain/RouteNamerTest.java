package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.example.playon.model.RouteStep;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RouteNamerTest {

    private static RouteStep step(String name, double dist) {
        RouteStep s = new RouteStep();
        s.name = name;
        s.distanceM = dist;
        return s;
    }

    @Test
    public void twoLongestStreets() {
        List<RouteStep> steps = new ArrayList<>();
        steps.add(step("Jalan Darmo", 900));
        steps.add(step("-", 300));
        steps.add(step("Jalan Diponegoro", 600));
        steps.add(step("Jalan Kecil", 100));
        steps.add(step("Jalan Darmo", 400));
        assertEquals("Jalan Darmo – Jalan Diponegoro", RouteNamer.name(steps));
    }

    @Test
    public void shortSecondStreet_onlyFirst() {
        List<RouteStep> steps = new ArrayList<>();
        steps.add(step("Jalan Darmo", 2000));
        steps.add(step("Gang Mawar", 100));
        assertEquals("Jalan Darmo", RouteNamer.name(steps));
    }

    @Test
    public void tooLongCombined_onlyFirst() {
        List<RouteStep> steps = new ArrayList<>();
        steps.add(step("Jalan Raya Prof. Dr. Ir. Soekarno", 1000));
        steps.add(step("Jalan Raya Kertajaya Indah", 900));
        assertEquals("Jalan Raya Prof. Dr. Ir. Soekarno", RouteNamer.name(steps));
    }

    @Test
    public void noNames_null() {
        List<RouteStep> steps = new ArrayList<>();
        steps.add(step("-", 500));
        steps.add(step(null, 500));
        steps.add(step("  ", 500));
        assertNull(RouteNamer.name(steps));
        assertNull(RouteNamer.name(Collections.emptyList()));
        assertNull(RouteNamer.name(null));
    }
}
