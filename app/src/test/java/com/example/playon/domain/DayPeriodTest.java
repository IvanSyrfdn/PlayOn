package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DayPeriodTest {

    @Test
    public void boundaries() {
        assertEquals(DayPeriod.NIGHT, DayPeriod.ofHour(3));
        assertEquals(DayPeriod.MORNING, DayPeriod.ofHour(4));
        assertEquals(DayPeriod.MORNING, DayPeriod.ofHour(10));
        assertEquals(DayPeriod.MIDDAY, DayPeriod.ofHour(11));
        assertEquals(DayPeriod.MIDDAY, DayPeriod.ofHour(14));
        assertEquals(DayPeriod.AFTERNOON, DayPeriod.ofHour(15));
        assertEquals(DayPeriod.AFTERNOON, DayPeriod.ofHour(17));
        assertEquals(DayPeriod.NIGHT, DayPeriod.ofHour(18));
        assertEquals(DayPeriod.NIGHT, DayPeriod.ofHour(0));
    }
}
