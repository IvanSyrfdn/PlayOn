package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.example.playon.domain.TurnAnnouncer.Cue;
import com.example.playon.domain.TurnAnnouncer.Phase;

import org.junit.Test;

public class TurnAnnouncerTest {

    @Test
    public void departureFirst_thenEarlyAndNow() {
        // Berangkat di 0 m, belok di 500 m, tiba di 900 m.
        TurnAnnouncer t = new TurnAnnouncer(new double[]{0, 500, 900});
        Cue start = t.onProgress(0);
        assertNotNull(start);
        assertEquals(0, start.step);

        assertNull(t.onProgress(300));
        Cue early = t.onProgress(405);
        assertEquals(1, early.step);
        assertEquals(Phase.EARLY, early.phase);
        assertEquals(95, early.distanceM, 1e-6);
        assertNull(t.onProgress(450));
        Cue now = t.onProgress(485);
        assertEquals(1, now.step);
        assertEquals(Phase.NOW, now.phase);
        assertNull(t.onProgress(500));

        assertEquals(Phase.EARLY, t.onProgress(810).phase);
        Cue arrive = t.onProgress(885);
        assertEquals(2, arrive.step);
        assertNull(t.onProgress(900));
    }

    @Test
    public void gpsJumpPastTurn_skipsIt() {
        TurnAnnouncer t = new TurnAnnouncer(new double[]{0, 200, 700});
        t.onProgress(0);
        assertNull(t.onProgress(260));         // belokan di 200 m sudah lewat
        assertEquals(2, t.onProgress(610).step);
    }

    @Test
    public void progressNeverGoesBack() {
        TurnAnnouncer t = new TurnAnnouncer(new double[]{0, 500});
        t.onProgress(0);
        t.onProgress(420);                      // EARLY
        assertNull(t.onProgress(300));          // GPS mundur: tidak mengulang
        assertEquals(420 + TurnAnnouncer.WINDOW_AHEAD_M, t.windowMax(), 1e-6);
    }

    @Test
    public void closeTurns_noEarlyCue() {
        TurnAnnouncer t = new TurnAnnouncer(new double[]{0, 100, 125});
        t.onProgress(0);
        assertEquals(1, t.onProgress(85).step);    // NOW untuk belokan pertama
        assertNull(t.onProgress(100));             // belokan kedua 25 m lagi: tanpa EARLY
        assertEquals(Phase.NOW, t.onProgress(106).phase);
    }

    @Test
    public void noSteps_nothing() {
        assertNull(new TurnAnnouncer(new double[0]).onProgress(10));
    }

    @Test
    public void midSentence_hurufPertamaDikecilkanKecualiSingkatan() {
        assertEquals("belok kiri sedikit", TurnAnnouncer.midSentence("Belok kiri sedikit"));
        assertEquals("ITS di kanan", TurnAnnouncer.midSentence("ITS di kanan"));
        assertEquals("", TurnAnnouncer.midSentence(""));
    }
}
