package com.example.playon.model;

/** Setting Record per akun (plan master bagian 9). Nilai awal = default di plan. */
public class RecordSettings {
    public static final int[] AUTO_PAUSE_CHOICES_S = {5, 10, 30};

    public boolean keepScreenOn = false;
    public boolean autoPause = true;
    public int autoPauseDelayS = 10;
    public boolean countSteps = true;       // hanya berlaku kalau HP punya Step Counter
    public boolean audioCues = true;        // P1
    public boolean voiceCoach = true;       // P1
    public boolean offRouteAlert = true;    // P1
    public boolean voiceNavigation = false; // P2
}
