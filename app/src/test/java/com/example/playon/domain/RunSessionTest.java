package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.playon.db.TrackPointEntity;
import com.example.playon.model.RunSnapshot;

import org.junit.Test;

public class RunSessionTest {

    private static final double M_PER_DEG_LAT = 6371000.0 * Math.PI / 180.0;
    private static final double LAT0 = -7.2820;
    private static final double LON0 = 112.7951;
    private static final long T0 = 1_700_000_000_000L;

    private static RunSession.Config config(boolean autoPause) {
        RunSession.Config c = new RunSession.Config();
        c.autoPause = autoPause;
        c.autoPauseDelayS = 10;
        c.hasAccelerometer = true;
        c.hasBarometer = false;
        c.countSteps = true;
        return c;
    }

    private static double lat(double northM) {
        return LAT0 + northM / M_PER_DEG_LAT;
    }

    private static TrackPointEntity fix(RunSession s, double northM, float acc, double speed, long ts) {
        return s.onLocation(lat(northM), LON0, Double.NaN, acc, speed, ts);
    }

    /** Lari lurus ke utara 3 m/s, satu fix per detik, dari detik "from" sampai "to". */
    private static double runStraight(RunSession s, double startM, int from, int to) {
        double m = startM;
        for (int i = from; i <= to; i++) {
            s.onStill(false, T0 + i * 1000L);
            fix(s, m, 5f, 3.0, T0 + i * 1000L);
            m += 3;
        }
        return m - 3;
    }

    @Test
    public void distanceAndDurationForSteadyRun() {
        RunSession s = new RunSession(config(true));
        s.start(T0);
        runStraight(s, 0, 0, 100);   // 101 fix, 100 selang x 3 m
        assertEquals(300, s.getDistanceM(), 1.0);
        assertEquals(100_000, s.getDurationMs(T0 + 100_000));
        // 300 m dalam 100 s = 333 s/km
        assertEquals(333.3, s.avgPaceSecPerKm(T0 + 100_000), 2);
        assertEquals(333.3, s.currentPaceSecPerKm(T0 + 100_000), 2);
        assertEquals(101, s.getTrack().size());
    }

    @Test
    public void inaccuratePointIsDropped() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        assertNotNull(fix(s, 0, 5f, 3, T0));
        assertNull(fix(s, 50, 30f, 3, T0 + 1000));
        assertEquals(0, s.getDistanceM(), 1e-9);
    }

    @Test
    public void jumpIsDropped() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        fix(s, 0, 5f, 3, T0);
        assertNull(fix(s, 100, 5f, 3, T0 + 1000));   // 100 m/s
        assertNotNull(fix(s, 3, 5f, 3, T0 + 2000));
        assertEquals(3, s.getDistanceM(), 0.1);
    }

    @Test
    public void jitterIgnoredWhileStill() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        s.onStill(true, T0);
        fix(s, 0, 5f, 0.1, T0);
        for (int i = 1; i <= 20; i++) {
            fix(s, (i % 2) * 2.0, 5f, 0.2, T0 + i * 1000L);
        }
        assertEquals(0, s.getDistanceM(), 1e-9);
    }

    @Test
    public void slowWalkIsCountedWhenMoving() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        s.onStill(false, T0);
        for (int i = 0; i <= 10; i++) {
            fix(s, i * 1.0, 5f, 1.0, T0 + i * 1000L);
        }
        assertEquals(10, s.getDistanceM(), 0.1);
    }

    @Test
    public void autoPauseAfterDelayAndStillTimeNotCounted() {
        RunSession s = new RunSession(config(true));
        s.start(T0);
        double at = runStraight(s, 0, 0, 60);
        // Berhenti di detik 61: accelerometer diam, kecepatan GPS 0.
        for (int i = 61; i <= 70; i++) {
            long t = T0 + i * 1000L;
            s.onStill(true, t);
            fix(s, at, 5f, 0.0, t);
        }
        assertEquals(RunSession.State.RUNNING, s.getState());
        s.tick(T0 + 71_000);
        assertEquals(RunSession.State.PAUSED, s.getState());
        assertTrue(s.isAutoPaused());
        assertEquals(1, s.getSegment());
        // Pause dihitung mulai detik 61, bukan detik 71.
        assertEquals(61_000, s.getDurationMs(T0 + 200_000));
    }

    @Test
    public void autoResumeAfterMovingThreeSeconds() {
        RunSession s = new RunSession(config(true));
        s.start(T0);
        double at = runStraight(s, 0, 0, 10);
        for (int i = 11; i <= 21; i++) {
            s.onStill(true, T0 + i * 1000L);
            fix(s, at, 5f, 0.0, T0 + i * 1000L);
        }
        assertTrue(s.isAutoPaused());

        s.onStill(false, T0 + 30_000);
        s.tick(T0 + 32_000);
        assertEquals(RunSession.State.PAUSED, s.getState());
        s.tick(T0 + 33_000);
        assertEquals(RunSession.State.RUNNING, s.getState());
    }

    @Test
    public void manualPauseDoesNotResumeByItself() {
        RunSession s = new RunSession(config(true));
        s.start(T0);
        runStraight(s, 0, 0, 10);
        s.pause(T0 + 10_000);
        runStraight(s, 30, 11, 20);
        assertEquals(RunSession.State.PAUSED, s.getState());
        assertFalse(s.isAutoPaused());
        assertEquals(10_000, s.getDurationMs(T0 + 20_000));
    }

    @Test
    public void gapBetweenSegmentsIsNotCounted() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        runStraight(s, 0, 0, 10);            // 30 m
        s.pause(T0 + 10_000);
        s.resume(T0 + 40_000);
        TrackPointEntity first = fix(s, 500, 5f, 3, T0 + 41_000);   // jauh dari titik terakhir
        assertNotNull(first);
        assertEquals(1, first.segment);
        fix(s, 503, 5f, 3, T0 + 42_000);
        assertEquals(33, s.getDistanceM(), 0.2);
        assertEquals(12_000, s.getDurationMs(T0 + 42_000));
    }

    @Test
    public void pointsWhilePausedAreNotSaved() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        fix(s, 0, 5f, 3, T0);
        s.pause(T0 + 1000);
        assertNull(fix(s, 3, 5f, 3, T0 + 2000));
        RunSnapshot snap = s.snapshot(T0 + 2000);
        assertTrue(snap.paused);
        assertTrue(snap.hasLocation);   // posisi di peta tetap bergerak
        assertEquals(lat(3), snap.lat, 1e-9);
    }

    @Test
    public void pauseReminderOnceAfterTwoMinutes() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        s.pause(T0 + 1000);
        assertFalse(s.consumePauseReminder(T0 + 1000 + RunSession.PAUSE_REMINDER_MS - 1));
        assertTrue(s.consumePauseReminder(T0 + 1000 + RunSession.PAUSE_REMINDER_MS));
        assertFalse(s.consumePauseReminder(T0 + 1000 + RunSession.PAUSE_REMINDER_MS + 5000));
        // Pause berikutnya memberi pengingat lagi.
        s.resume(T0 + 200_000);
        s.pause(T0 + 210_000);
        assertTrue(s.consumePauseReminder(T0 + 210_000 + RunSession.PAUSE_REMINDER_MS));
    }

    @Test
    public void autoPauseWithoutAccelerometerUsesGpsSpeed() {
        RunSession.Config c = config(true);
        c.hasAccelerometer = false;
        RunSession s = new RunSession(c);
        s.start(T0);
        for (int i = 0; i <= 10; i++) {
            fix(s, 0, 5f, 0.1, T0 + i * 1000L);
        }
        assertTrue(s.isAutoPaused());
        // Kecepatan naik lagi selama 3 detik: lanjut.
        for (int i = 11; i <= 14; i++) {
            fix(s, (i - 10) * 3.0, 5f, 3.0, T0 + i * 1000L);
        }
        assertEquals(RunSession.State.RUNNING, s.getState());
    }

    @Test
    public void autoPauseDisabledKeepsRunning() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        s.onStill(true, T0);
        for (int i = 0; i <= 60; i++) {
            fix(s, 0, 5f, 0.0, T0 + i * 1000L);
        }
        assertEquals(RunSession.State.RUNNING, s.getState());
    }

    @Test
    public void stepsCountedOnlyWhileRunning() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        s.onStepCounter(1000, T0);
        s.onStepCounter(1100, T0 + 30_000);
        s.pause(T0 + 30_000);
        s.onStepCounter(1150, T0 + 40_000);
        assertEquals(100, s.getSteps());

        RunSession.Config off = config(false);
        off.countSteps = false;
        RunSession noSteps = new RunSession(off);
        noSteps.start(T0);
        noSteps.onStepCounter(10, T0);
        assertEquals(-1, noSteps.getSteps());
        assertEquals(-1, noSteps.snapshot(T0).steps);
    }

    @Test
    public void elevationFromGpsWhenNoBarometer() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        s.onStill(false, T0);
        for (int i = 0; i <= 100; i++) {
            s.onLocation(lat(i * 3.0), LON0, 10 + i * 0.3, 5f, 3, T0 + i * 1000L);   // naik 30 m
        }
        assertTrue(s.getElevationGainM() > 20);
        // Data barometer diabaikan kalau HP tidak punya barometer.
        s.onPressureAltitude(1000);
        assertTrue(s.getElevationGainM() < 40);
    }

    @Test
    public void elevationFromBarometerIgnoresGps() {
        RunSession.Config c = config(false);
        c.hasBarometer = true;
        RunSession s = new RunSession(c);
        s.start(T0);
        for (int i = 0; i <= 50; i++) {
            s.onLocation(lat(i * 3.0), LON0, i * 10.0, 5f, 3, T0 + i * 1000L);
        }
        assertEquals(0, s.getElevationGainM(), 1e-9);
        for (int i = 0; i <= 300; i++) {
            s.onPressureAltitude(i * 0.05);   // naik 15 m
        }
        assertTrue(s.getElevationGainM() > 10);
    }

    @Test
    public void gpsReadyFollowsAccuracy() {
        RunSession s = new RunSession(config(false));
        fix(s, 0, 30f, 0, T0);
        assertFalse(s.snapshot(T0).gpsReady);
        fix(s, 0, 8f, 0, T0 + 1000);
        assertTrue(s.snapshot(T0 + 1000).gpsReady);
        assertFalse(s.snapshot(T0 + 1000 + GpsReadiness.MAX_FIX_AGE_MS + 1).gpsReady);
    }

    @Test
    public void finishStopsClock() {
        RunSession s = new RunSession(config(false));
        s.start(T0);
        s.finish(T0 + 5000);
        assertEquals(RunSession.State.FINISHED, s.getState());
        assertEquals(5000, s.getDurationMs(T0 + 60_000));
    }
}
