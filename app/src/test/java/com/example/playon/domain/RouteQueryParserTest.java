package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RouteQueryParserTest {

    private static final double EPS = 1e-6;

    @Test
    public void kmAndMinutes() {
        RouteQueryParser.Query q = RouteQueryParser.parse("5 km dalam 30 menit");
        assertEquals(5000, q.distanceM, EPS);
        assertEquals(1800, q.timeS);
        assertTrue(q.hasDistance());
    }

    @Test
    public void decimalComma_noSpace_shortUnits() {
        RouteQueryParser.Query q = RouteQueryParser.parse("Lari 3,5km 25 mnt");
        assertEquals(3500, q.distanceM, EPS);
        assertEquals(1500, q.timeS);
    }

    @Test
    public void decimalDot() {
        assertEquals(7200, RouteQueryParser.parse("7.2 km").distanceM, EPS);
    }

    @Test
    public void distanceOnly_noTime() {
        RouteQueryParser.Query q = RouteQueryParser.parse("rute 10 km");
        assertEquals(10000, q.distanceM, EPS);
        assertEquals(0, q.timeS);
    }

    @Test
    public void hoursAndMinutes() {
        RouteQueryParser.Query q = RouteQueryParser.parse("21 km 2 jam 15 menit");
        assertEquals(21000, q.distanceM, EPS);
        assertEquals(2 * 3600 + 15 * 60, q.timeS);
    }

    @Test
    public void fractionalHour() {
        assertEquals(5400, RouteQueryParser.parse("15 km 1,5 jam").timeS);
    }

    @Test
    public void meters() {
        assertEquals(800, RouteQueryParser.parse("800 m santai").distanceM, EPS);
        assertEquals(1200, RouteQueryParser.parse("1200 meter").distanceM, EPS);
    }

    @Test
    public void kilo() {
        assertEquals(5000, RouteQueryParser.parse("5 kilo aja").distanceM, EPS);
    }

    @Test
    public void minutesNotMistakenForMeters() {
        RouteQueryParser.Query q = RouteQueryParser.parse("30 menit");
        assertFalse(q.hasDistance());
        assertEquals(1800, q.timeS);
    }

    @Test
    public void notUnderstood() {
        assertFalse(RouteQueryParser.parse("taman dekat rumah").hasDistance());
        assertFalse(RouteQueryParser.parse("").hasDistance());
        assertFalse(RouteQueryParser.parse(null).hasDistance());
    }

    @Test
    public void wordsContainingUnitLetters_ignored() {
        // "2 mangga" bukan meter.
        assertFalse(RouteQueryParser.parse("2 mangga").hasDistance());
    }
}
