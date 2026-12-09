package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RunFormatTest {

    @Test
    public void durationUnderAnHour() {
        assertEquals("0:00", RunFormat.duration(0));
        assertEquals("4:05", RunFormat.duration(245));
        assertEquals("59:59", RunFormat.duration(3599));
    }

    @Test
    public void durationWithHours() {
        assertEquals("1:00:00", RunFormat.duration(3600));
        assertEquals("1:02:03", RunFormat.duration(3723));
    }

    @Test
    public void negativeDurationIsZero() {
        assertEquals("0:00", RunFormat.duration(-5));
    }

    @Test
    public void kmFloorsToHundredths() {
        assertEquals("0,00", RunFormat.km(0));
        assertEquals("0,00", RunFormat.km(9.9));
        assertEquals("2,45", RunFormat.km(2457));
        assertEquals("0,99", RunFormat.km(999.9));
        assertEquals("1,00", RunFormat.km(1000));
        assertEquals("42,19", RunFormat.km(42195));
    }

    @Test
    public void kmHandlesInvalid() {
        assertEquals("0,00", RunFormat.km(Double.NaN));
        assertEquals("0,00", RunFormat.km(-3));
    }

    @Test
    public void metersRounded() {
        assertEquals("13", RunFormat.meters(12.6));
        assertEquals("0", RunFormat.meters(Double.NaN));
    }
}
