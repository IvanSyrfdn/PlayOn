package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.playon.db.RunEntity;
import com.example.playon.domain.StreakCalculator.DayState;
import com.example.playon.domain.StreakCalculator.Repair;
import com.example.playon.domain.StreakCalculator.Result;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class StreakCalculatorTest {

    /** Senin, 7 Desember 2026. */
    private static final LocalDate MON = LocalDate.of(2026, 12, 7);

    private static List<LocalDate> days(LocalDate... d) {
        return Arrays.asList(d);
    }

    private static Result calc(List<LocalDate> runs, LocalDate today) {
        return StreakCalculator.compute(runs, Collections.emptyList(), today);
    }

    private static RunEntity run(ZonedDateTime start, double distM, int durS) {
        RunEntity r = new RunEntity();
        r.startTs = start.toInstant().toEpochMilli();
        r.actualDistM = distM;
        r.durationS = durS;
        return r;
    }

    @Test
    public void runDay_needsOneKmOrTenMinutes() {
        assertTrue(StreakCalculator.isRunDay(1000, 0));
        assertTrue(StreakCalculator.isRunDay(0, 600));
        assertFalse(StreakCalculator.isRunDay(999, 599));
    }

    @Test
    public void runDays_useLocalDateAndSkipShortRuns() {
        ZoneId wib = ZoneId.of("Asia/Jakarta");
        List<RunEntity> runs = Arrays.asList(
                run(ZonedDateTime.of(2026, 12, 7, 23, 30, 0, 0, wib), 1200, 400),
                run(ZonedDateTime.of(2026, 12, 8, 6, 0, 0, 0, wib), 300, 120));
        assertEquals(days(MON), StreakCalculator.runDays(runs, wib));
    }

    @Test
    public void noRuns_zeroStreak() {
        Result r = calc(Collections.emptyList(), MON);
        assertEquals(0, r.count);
        assertFalse(r.alive);
        assertNull(r.repairableDay);
        assertEquals(1, r.quotaTotal);
    }

    @Test
    public void consecutiveDays_countEach() {
        Result r = calc(days(MON, MON.plusDays(1)), MON.plusDays(1));
        assertEquals(2, r.count);
        assertTrue(r.alive);
        assertTrue(r.ranToday);
    }

    @Test
    public void restDay_keepsStreakWithoutAdding() {
        Result r = calc(days(MON, MON.plusDays(2)), MON.plusDays(2));
        assertEquals(2, r.count);
        assertEquals(DayState.REST, r.state(MON.plusDays(1)));
    }

    @Test
    public void multipleRunsSameDay_countOnce() {
        Result r = calc(days(MON, MON, MON.plusDays(1)), MON.plusDays(1));
        assertEquals(2, r.count);
    }

    @Test
    public void twoRestDays_stillAlive_deadlineIsThirdDay() {
        Result r = calc(days(MON), MON.plusDays(2));
        assertTrue(r.alive);
        assertEquals(1, r.count);
        assertEquals(MON.plusDays(3), r.deadline);
        assertEquals(1, r.daysLeft());
        assertFalse(r.ranToday);
    }

    @Test
    public void thirdDayWithoutRun_isLastChance() {
        Result r = calc(days(MON), MON.plusDays(3));
        assertTrue(r.alive);
        assertEquals(0, r.daysLeft());
    }

    @Test
    public void breaksAfterThreeDaysWithoutRun() {
        Result r = calc(days(MON, MON.plusDays(1)), MON.plusDays(5));
        assertFalse(r.alive);
        assertEquals(0, r.count);
    }

    @Test
    public void runAfterBreak_startsFromOne() {
        // Sen, Sel lari; Rab-Jum kosong (putus Jum); Sab lari lagi.
        Result r = calc(days(MON, MON.plusDays(1), MON.plusDays(5)), MON.plusDays(5));
        assertTrue(r.alive);
        assertEquals(1, r.count);
    }

    @Test
    public void runDayFourDaysLater_breaks() {
        Result r = calc(days(MON, MON.plusDays(4)), MON.plusDays(4));
        assertEquals(1, r.count);
    }

    @Test
    public void runDayThreeDaysLater_continues() {
        Result r = calc(days(MON, MON.plusDays(3)), MON.plusDays(3));
        assertEquals(2, r.count);
    }

    @Test
    public void repairWindow_twoDaysAfterBreakDay() {
        List<LocalDate> runs = days(MON, MON.plusDays(1));
        LocalDate breakDay = MON.plusDays(4);
        // Hari putus sendiri belum terlewat: masih bisa lari.
        assertNull(calc(runs, breakDay).repairableDay);
        Result r = calc(runs, breakDay.plusDays(1));
        assertEquals(breakDay, r.repairableDay);
        assertEquals(breakDay.plusDays(2), r.repairDeadline);
        assertEquals(2, r.countIfRepaired);
        assertTrue(r.canRepair());
        assertEquals(breakDay, calc(runs, breakDay.plusDays(2)).repairableDay);
        assertNull(calc(runs, breakDay.plusDays(3)).repairableDay);
    }

    @Test
    public void repair_keepsStreakWithoutAddingAndMovesDeadline() {
        LocalDate breakDay = MON.plusDays(4);
        LocalDate today = breakDay.plusDays(1);
        Result r = StreakCalculator.compute(days(MON, MON.plusDays(1)),
                Collections.singletonList(new Repair(breakDay, today)), today);
        assertTrue(r.alive);
        assertEquals(2, r.count);
        assertEquals(breakDay.plusDays(3), r.deadline);
        assertNull(r.repairableDay);
        assertEquals(1, r.quotaUsed);
        assertEquals(0, r.quotaLeft());
        assertEquals(DayState.REPAIRED, r.state(breakDay));
        assertEquals(DayState.REST, r.state(MON.plusDays(2)));
    }

    @Test
    public void repair_stillOfferedAfterRunningAgain() {
        // Putus di hari ke-4, tapi lari lagi di hari ke-5 sebelum memulihkan.
        LocalDate breakDay = MON.plusDays(4);
        List<LocalDate> runs = days(MON, MON.plusDays(1), breakDay.plusDays(1));
        Result r = calc(runs, breakDay.plusDays(1));
        assertEquals(1, r.count);
        assertEquals(breakDay, r.repairableDay);
        assertEquals(3, r.countIfRepaired);

        Result after = StreakCalculator.compute(runs,
                Collections.singletonList(new Repair(breakDay, breakDay.plusDays(1))),
                breakDay.plusDays(1));
        assertEquals(3, after.count);
    }

    @Test
    public void quota_noRepairWhenUsedUp() {
        LocalDate breakDay = MON.plusDays(4);
        LocalDate today = breakDay.plusDays(1);
        // Pemulihan lain sudah dipakai bulan ini.
        Repair earlier = new Repair(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2));
        Result r = StreakCalculator.compute(days(MON, MON.plusDays(1)),
                Collections.singletonList(earlier), today);
        assertEquals(breakDay, r.repairableDay);
        assertFalse(r.canRepair());
    }

    @Test
    public void quota_resetsEachMonth() {
        Repair lastMonth = new Repair(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 21));
        Result r = StreakCalculator.compute(days(MON),
                Collections.singletonList(lastMonth), MON);
        assertEquals(0, r.quotaUsed);
        assertEquals(1, r.quotaLeft());
    }

    @Test
    public void quota_bonusForEveryTenRunDaysInMonth() {
        List<LocalDate> runs = new ArrayList<>();
        LocalDate start = LocalDate.of(2026, 11, 25);
        for (int i = 0; i < 21; i++) {
            runs.add(start.plusDays(i));       // 25 Nov ... 15 Des
        }
        // Hari ke-10 = 4 Des, hari ke-20 = 14 Des: dua bonus di Desember.
        Result r = calc(runs, LocalDate.of(2026, 12, 15));
        assertEquals(21, r.count);
        assertEquals(3, r.quotaTotal);
        // Di akhir November baru 6 hari lari: tanpa bonus.
        assertEquals(1, calc(runs, LocalDate.of(2026, 11, 30)).quotaTotal);
    }

    @Test
    public void calendarStates() {
        // Sen lari, Sel-Rab rest, Kam lari, lalu putus (Jum-Min kosong), Sen depan hari ini.
        List<LocalDate> runs = days(MON, MON.plusDays(3));
        Result r = calc(runs, MON.plusDays(7));
        assertEquals(DayState.RUN, r.state(MON));
        assertEquals(DayState.REST, r.state(MON.plusDays(1)));
        assertEquals(DayState.REST, r.state(MON.plusDays(2)));
        assertEquals(DayState.RUN, r.state(MON.plusDays(3)));
        // Rest sebelum hari putus tidak lagi aman.
        assertEquals(DayState.NONE, r.state(MON.plusDays(4)));
        assertEquals(DayState.NONE, r.state(MON.plusDays(6)));
        assertEquals(DayState.NONE, r.state(MON.plusDays(9)));
        assertEquals(DayState.NONE, r.state(MON.minusDays(1)));
    }

    @Test
    public void calendar_restUpToTodayWhileAlive() {
        Result r = calc(days(MON), MON.plusDays(2));
        assertEquals(DayState.REST, r.state(MON.plusDays(1)));
        assertEquals(DayState.REST, r.state(MON.plusDays(2)));
        assertEquals(DayState.NONE, r.state(MON.plusDays(3)));
    }

    @Test
    public void futureRuns_ignored() {
        Result r = calc(days(MON, MON.plusDays(1)), MON);
        assertEquals(1, r.count);
    }
}
