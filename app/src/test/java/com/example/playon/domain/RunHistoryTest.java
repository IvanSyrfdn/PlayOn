package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.TimeZone;

public class RunHistoryTest {

    private static final TimeZone TZ = TimeZone.getTimeZone("Asia/Jakarta");
    private static final double EPS = 1e-6;

    private static long at(int day, int hour) {
        Calendar c = Calendar.getInstance(TZ);
        c.clear();
        c.set(2026, Calendar.DECEMBER, day, hour, 0, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void empty() {
        RunHistory h = RunHistory.of(Collections.emptyList(), at(9, 12), TZ);
        assertTrue(Double.isNaN(h.avgPaceSecPerKm));
        assertEquals(-1, h.daysSinceLastRun);
        assertEquals(0, h.count);
    }

    @Test
    public void averagesPaceOverTotalDistance() {
        RunHistory h = RunHistory.of(Arrays.asList(
                new RunHistory.Entry(5000, 1800, at(5, 6)),     // 6:00
                new RunHistory.Entry(3000, 1260, at(7, 6)),     // 7:00
                new RunHistory.Entry(100, 60, at(8, 6))),       // terlalu pendek, dibuang
                at(9, 20), TZ);
        assertEquals(3060 / 8.0, h.avgPaceSecPerKm, EPS);
        assertEquals(4000, h.avgDistanceM, EPS);
        assertEquals(5000, h.longestM, EPS);
        assertEquals(2, h.daysSinceLastRun);   // 7 Des → 9 Des, lari 8 Des tidak dihitung
        assertEquals(2, h.count);
    }

    @Test
    public void daysCountedByCalendarDay() {
        RunHistory h = RunHistory.of(Collections.singletonList(
                new RunHistory.Entry(5000, 1800, at(8, 23))), at(9, 1), TZ);
        assertEquals(1, h.daysSinceLastRun);
    }
}
