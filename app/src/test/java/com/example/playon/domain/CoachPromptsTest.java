package com.example.playon.domain;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CoachPromptsTest {

    @Test
    public void query_containsTextPaceAndKeys() {
        String p = CoachPrompts.query("lari \"santai\"\nsetengah jam", 360);
        assertTrue(p, p.contains("lari 'santai' setengah jam"));
        assertTrue(p, p.contains("6:00"));
        assertTrue(p.contains("distanceM") && p.contains("timeS") && p.contains("preference"));
    }

    @Test
    public void query_noPace_usesDefault() {
        assertTrue(CoachPrompts.query("x", Double.NaN).contains("7:00"));
    }

    @Test
    public void preRun_withTarget() {
        RunFacts.PreRun f = new RunFacts.PreRun();
        f.distanceM = 5000;
        f.targetTimeS = 1800;
        f.avgPaceSecPerKm = 380;
        f.daysSinceLastRun = 1;
        f.hourOfDay = 17;
        String p = CoachPrompts.preRun(f);
        assertTrue(p, p.contains("5,00 km"));
        assertTrue(p, p.contains("pace 6:00 per km"));
        assertTrue(p, p.contains("6:20"));
        assertTrue(p, p.contains("kemarin"));
        assertTrue(p, p.contains("sore"));
    }

    @Test
    public void preRun_firstRun_noTarget() {
        RunFacts.PreRun f = new RunFacts.PreRun();
        f.distanceM = 3000;
        String p = CoachPrompts.preRun(f);
        assertTrue(p.contains("Tanpa target waktu"));
        assertTrue(p.contains("lari pertama"));
        assertFalse(p.contains("Lari terakhir"));
    }

    @Test
    public void postRun_listsSplitsAndCadence() {
        RunFacts.PostRun f = new RunFacts.PostRun();
        f.distanceM = 2100;
        f.durationS = 780;
        f.splitPaces.add(370.0);
        f.splitPaces.add(365.0);
        f.steps = 2080;
        f.elevGainM = 12;
        f.withRoute = true;
        f.hourOfDay = 6;
        String p = CoachPrompts.postRun(f);
        assertTrue(p, p.contains("km 1 6:10, km 2 6:05"));
        assertTrue(p, p.contains("cadence 160"));
        assertTrue(p, p.contains("12 m"));
        assertTrue(p, p.contains("mengikuti rute"));
        assertTrue(p, p.contains("pagi"));
    }
}
