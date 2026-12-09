package com.example.playon.domain;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StillnessDetectorTest {

    private static final float G = 9.81f;

    @Test
    public void flatPhoneIsStill() {
        StillnessDetector d = new StillnessDetector();
        for (int i = 0; i < 40; i++) {
            d.add(0f, 0f, G + (i % 2 == 0 ? 0.02f : -0.02f), i * 60L);
        }
        assertTrue(d.isStill());
    }

    @Test
    public void runningIsNotStill() {
        StillnessDetector d = new StillnessDetector();
        for (int i = 0; i < 40; i++) {
            // Hentakan lari: magnitudo naik-turun beberapa m/s²
            float bounce = (float) (4 * Math.sin(i * 0.9));
            d.add(1f, 2f, G + bounce, i * 60L);
        }
        assertFalse(d.isStill());
    }

    @Test
    public void needsMinimumSamplesBeforeDeciding() {
        StillnessDetector d = new StillnessDetector();
        for (int i = 0; i < StillnessDetector.MIN_SAMPLES - 1; i++) {
            assertFalse(d.add(0f, 0f, G, i * 60L));
        }
        assertTrue(d.add(0f, 0f, G, StillnessDetector.MIN_SAMPLES * 60L));
    }

    @Test
    public void becomesStillAfterOldMovementLeavesWindow() {
        StillnessDetector d = new StillnessDetector();
        long t = 0;
        for (int i = 0; i < 30; i++, t += 60) {
            d.add(0f, 0f, G + (float) (4 * Math.sin(i)), t);
        }
        assertFalse(d.isStill());
        // Setelah lebih dari satu jendela diam, keputusan berubah.
        long end = t + StillnessDetector.WINDOW_MS + 500;
        for (; t <= end; t += 60) {
            d.add(0f, 0f, G, t);
        }
        assertTrue(d.isStill());
    }
}
