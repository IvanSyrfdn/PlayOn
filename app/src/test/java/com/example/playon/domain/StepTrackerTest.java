package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StepTrackerTest {

    @Test
    public void firstValueIsBaseline() {
        StepTracker t = new StepTracker();
        t.onSensorTotal(12_000, 0, true);
        assertEquals(0, t.getSteps());
        t.onSensorTotal(12_050, 1000, true);
        assertEquals(50, t.getSteps());
    }

    @Test
    public void stepsDuringPauseAreNotCounted() {
        StepTracker t = new StepTracker();
        t.onSensorTotal(100, 0, true);
        t.onSensorTotal(200, 1000, true);     // +100
        t.onSensorTotal(260, 2000, false);    // pause: +60 diabaikan
        t.onSensorTotal(300, 3000, true);     // +40
        assertEquals(140, t.getSteps());
    }

    @Test
    public void sensorResetStartsNewBaseline() {
        StepTracker t = new StepTracker();
        t.onSensorTotal(5000, 0, true);
        t.onSensorTotal(5100, 1000, true);
        t.onSensorTotal(20, 2000, true);      // HP restart
        t.onSensorTotal(70, 3000, true);
        assertEquals(150, t.getSteps());
    }

    @Test
    public void cadenceFromWindow() {
        StepTracker t = new StepTracker();
        // 3 langkah per detik = 180 spm
        for (int s = 0; s <= 30; s++) {
            t.onSensorTotal(1000 + s * 3L, s * 1000L, true);
        }
        assertEquals(180, t.cadenceSpm(30_000));
    }

    @Test
    public void cadenceUnknownWithTooLittleData() {
        StepTracker t = new StepTracker();
        t.onSensorTotal(0, 0, true);
        t.onSensorTotal(10, 3000, true);
        assertEquals(-1, t.cadenceSpm(3000));
    }
}
