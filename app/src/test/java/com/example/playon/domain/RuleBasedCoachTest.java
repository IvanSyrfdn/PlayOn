package com.example.playon.domain;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class RuleBasedCoachTest {

    private static RunFacts.PreRun pre(double distM, int timeS, double avgPace) {
        RunFacts.PreRun f = new RunFacts.PreRun();
        f.distanceM = distM;
        f.targetTimeS = timeS;
        f.avgPaceSecPerKm = avgPace;
        f.avgDistanceM = Double.isNaN(avgPace) ? 0 : 4000;
        f.longestM = Double.isNaN(avgPace) ? 0 : 6000;
        f.daysSinceLastRun = Double.isNaN(avgPace) ? -1 : 1;
        f.hourOfDay = 6;
        return f;
    }

    private static int sentences(String s) {
        return s.split("(?<=[.!?])\\s+").length;
    }

    @Test
    public void preRun_firstRun() {
        String t = RuleBasedCoach.preRunTip(pre(3000, 0, Double.NaN));
        assertTrue(t, t.contains("pertama"));
        assertTrue(sentences(t) <= 3);
    }

    @Test
    public void preRun_targetFasterThanUsual() {
        // Target 5:00 vs biasa 6:00.
        String t = RuleBasedCoach.preRunTip(pre(5000, 1500, 360));
        assertTrue(t, t.contains("lebih cepat 60 detik"));
        assertTrue(t, t.contains("6:00"));
    }

    @Test
    public void preRun_targetSlowerThanUsual() {
        String t = RuleBasedCoach.preRunTip(pre(5000, 2400, 360));   // 8:00
        assertTrue(t, t.contains("lebih santai"));
    }

    @Test
    public void preRun_targetSimilar() {
        String t = RuleBasedCoach.preRunTip(pre(5000, 1850, 360));   // 6:10
        assertTrue(t, t.contains("mirip"));
    }

    @Test
    public void preRun_longerThanEver() {
        String t = RuleBasedCoach.preRunTip(pre(8000, 0, 360));
        assertTrue(t, t.contains("lebih jauh dari lari terjauhmu"));
        assertTrue(t, t.contains("air minum"));
    }

    @Test
    public void preRun_longBreak_suggestsWarmUp() {
        RunFacts.PreRun f = pre(3000, 0, 360);
        f.daysSinceLastRun = 6;
        assertTrue(RuleBasedCoach.preRunTip(f).contains("6 hari"));
    }

    private static RunFacts.PostRun post(double distM, int durationS, Double... splits) {
        RunFacts.PostRun f = new RunFacts.PostRun();
        f.distanceM = distM;
        f.durationS = durationS;
        f.splitPaces.addAll(Arrays.asList(splits));
        f.hourOfDay = 6;
        return f;
    }

    @Test
    public void summary_shortRun() {
        String t = RuleBasedCoach.runSummary(post(400, 180));
        assertTrue(t, t.contains("Lari singkat"));
    }

    @Test
    public void summary_targetReached() {
        RunFacts.PostRun f = post(5000, 1750, 355.0, 350.0, 350.0, 348.0, 347.0);
        f.targetDistM = 5000;
        f.targetTimeS = 1800;   // 6:00
        String t = RuleBasedCoach.runSummary(f);
        assertTrue(t, t.contains("tercapai"));
        assertTrue(sentences(t) <= 3);
    }

    @Test
    public void summary_behindTarget() {
        RunFacts.PostRun f = post(5000, 2000);
        f.targetDistM = 5000;
        f.targetTimeS = 1800;
        assertTrue(RuleBasedCoach.runSummary(f).contains("di belakang target"));
    }

    @Test
    public void summary_negativeSplit() {
        String t = RuleBasedCoach.runSummary(post(3000, 1080, 370.0, 360.0, 350.0));
        assertTrue(t, t.contains("negative split"));
    }

    @Test
    public void summary_consistent() {
        String t = RuleBasedCoach.runSummary(post(3000, 1080, 360.0, 365.0, 362.0));
        assertTrue(t, t.contains("konsisten"));
    }

    @Test
    public void summary_slowdown_namesSlowestKm() {
        String t = RuleBasedCoach.runSummary(post(3000, 1140, 350.0, 400.0, 390.0));
        assertTrue(t, t.contains("km 2"));
    }

    @Test
    public void summary_comparesWithPrevious() {
        RunFacts.PostRun f = post(3000, 1050, 350.0, 350.0, 350.0);
        f.prevAvgPaceSecPerKm = 380;
        assertTrue(RuleBasedCoach.runSummary(f).contains("lebih cepat dari rata-ratamu"));
        f.prevAvgPaceSecPerKm = Double.NaN;
        assertTrue(RuleBasedCoach.runSummary(f).contains("lari pertamamu"));
    }
}
