package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import com.example.playon.db.RunEntity;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.TimeZone;

public class PeriodStatsTest {

    private static final TimeZone WIB = TimeZone.getTimeZone("Asia/Jakarta");

    private static long at(int year, int month, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance(WIB);
        c.clear();
        c.set(year, month - 1, day, hour, minute, 0);
        return c.getTimeInMillis();
    }

    private static RunEntity run(long startTs, double distM, int durS, double elev) {
        RunEntity r = new RunEntity();
        r.startTs = startTs;
        r.actualDistM = distM;
        r.durationS = durS;
        r.elevGainM = elev;
        return r;
    }

    @Test
    public void weekStartsOnMonday() {
        // Rabu 9 Des 2026 → Senin 7 Des 2026.
        assertEquals(at(2026, 12, 7, 0, 0), PeriodStats.weekStart(at(2026, 12, 9, 15, 30), WIB));
        // Senin sendiri.
        assertEquals(at(2026, 12, 7, 0, 0), PeriodStats.weekStart(at(2026, 12, 7, 0, 0), WIB));
        // Minggu 13 Des masih minggu yang sama.
        assertEquals(at(2026, 12, 7, 0, 0), PeriodStats.weekStart(at(2026, 12, 13, 23, 59), WIB));
    }

    @Test
    public void weekStartAcrossMonthBoundary() {
        // Kamis 1 Jan 2026 → Senin 29 Des 2025.
        assertEquals(at(2025, 12, 29, 0, 0), PeriodStats.weekStart(at(2026, 1, 1, 8, 0), WIB));
    }

    @Test
    public void monthStartAndLength() {
        assertEquals(at(2026, 12, 1, 0, 0), PeriodStats.monthStart(at(2026, 12, 9, 15, 0), WIB));
        assertEquals(31, PeriodStats.daysInMonth(at(2026, 12, 9, 15, 0), WIB));
        assertEquals(28, PeriodStats.daysInMonth(at(2026, 2, 9, 15, 0), WIB));
    }

    @Test
    public void dayIndexInRange() {
        long monday = at(2026, 12, 7, 0, 0);
        assertEquals(0, PeriodStats.dayIndex(monday, at(2026, 12, 7, 6, 0), WIB));
        assertEquals(2, PeriodStats.dayIndex(monday, at(2026, 12, 9, 23, 59), WIB));
        assertEquals(6, PeriodStats.dayIndex(monday, at(2026, 12, 13, 12, 0), WIB));
        assertEquals(-1, PeriodStats.dayIndex(monday, at(2026, 12, 6, 23, 0), WIB));
    }

    @Test
    public void sumsPerDayAndTotals() {
        long monday = at(2026, 12, 7, 0, 0);
        PeriodStats s = PeriodStats.of(Arrays.asList(
                run(at(2026, 12, 7, 6, 0), 5000, 1800, 12),
                run(at(2026, 12, 7, 18, 0), 2000, 700, 3),
                run(at(2026, 12, 9, 6, 0), 3500, 1200, 0),
                run(at(2026, 12, 14, 6, 0), 9999, 9999, 99)    // minggu depan: diabaikan
        ), monday, 7, WIB);

        assertEquals(7000, s.distancePerDayM[0], 1e-9);
        assertEquals(0, s.distancePerDayM[1], 1e-9);
        assertEquals(3500, s.distancePerDayM[2], 1e-9);
        assertEquals(10500, s.totalDistanceM, 1e-9);
        assertEquals(3700, s.totalDurationS);
        assertEquals(15, s.totalElevGainM, 1e-9);
        assertEquals(3, s.runCount);
    }

    @Test
    public void emptyList() {
        PeriodStats s = PeriodStats.of(Collections.emptyList(), at(2026, 12, 7, 0, 0), 7, WIB);
        assertEquals(7, s.distancePerDayM.length);
        assertEquals(0, s.totalDistanceM, 1e-9);
        assertEquals(0, s.runCount);
    }

    @Test
    public void addDays() {
        assertEquals(at(2026, 12, 14, 0, 0), PeriodStats.addDays(at(2026, 12, 7, 0, 0), 7, WIB));
    }
}
