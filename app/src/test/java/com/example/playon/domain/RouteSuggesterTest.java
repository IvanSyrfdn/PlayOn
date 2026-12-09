package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class RouteSuggesterTest {

    private static final double EPS = 1e-6;

    @Test
    public void average_ignoresShortRuns() {
        assertEquals(5000, RouteSuggester.averageM(Arrays.asList(4000.0, 200.0, 6000.0)), EPS);
    }

    @Test
    public void average_usesOnlyRecentRuns() {
        List<Double> runs = new ArrayList<>(Collections.nCopies(RouteSuggester.RECENT_RUNS, 2000.0));
        runs.add(20000.0);   // lari lama, di luar 10 terbaru
        assertEquals(2000, RouteSuggester.averageM(runs), EPS);
    }

    @Test
    public void average_noHistory_usesDefault() {
        assertEquals(RouteSuggester.DEFAULT_AVG_M, RouteSuggester.averageM(null), EPS);
        assertEquals(RouteSuggester.DEFAULT_AVG_M,
                RouteSuggester.averageM(Collections.singletonList(100.0)), EPS);
    }

    @Test
    public void keepStreak_is70Percent_roundedTo100m() {
        assertEquals(3600, RouteSuggester.keepStreakM(5200), EPS);   // 3,64 km
    }

    @Test
    public void keepStreak_hasMinimum() {
        assertEquals(1500, RouteSuggester.keepStreakM(1000), EPS);
    }

    @Test
    public void levelUp_is120Percent() {
        assertEquals(6200, RouteSuggester.levelUpM(5200), EPS);   // 6,24 km
    }

    @Test
    public void levelUp_alwaysLongerThanKeepStreak() {
        // Rata-rata kecil: 120% (1,2 km) di bawah minimal jaga streak (1,5 km).
        assertTrue(RouteSuggester.levelUpM(1000) > RouteSuggester.keepStreakM(1000));
    }

    @Test
    public void levelUpIsLonger_comparesActualRoutes() {
        // Kasus ITS: "Naik level" 2,37 km hampir sama dengan "Jaga streak" 2,5 km.
        assertFalse(RouteSuggester.levelUpIsLonger(2500, 2370));
        assertFalse(RouteSuggester.levelUpIsLonger(2500, 2700));   // kurang dari 10% lebih jauh
        assertTrue(RouteSuggester.levelUpIsLonger(2500, 2750));
        assertTrue(RouteSuggester.levelUpIsLonger(2500, 3600));
    }

    @Test
    public void clampedToValidationRange() {
        assertEquals(RunValidator.MAX_DIST_M, RouteSuggester.levelUpM(40000), EPS);
    }

    @Test
    public void estimateTime() {
        assertEquals(1800, RouteSuggester.estimateTimeS(5000, 360));
        assertEquals(2100, RouteSuggester.estimateTimeS(5000, Double.NaN));   // pace acuan 7:00
    }
}
