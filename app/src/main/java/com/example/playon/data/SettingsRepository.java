package com.example.playon.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.playon.model.RecordSettings;

/** Setting Record disimpan di SharedPreferences per user: settings_&lt;userId&gt;. */
public class SettingsRepository {

    private static final String KEY_KEEP_SCREEN_ON = "keep_screen_on";
    private static final String KEY_AUTO_PAUSE = "auto_pause";
    private static final String KEY_AUTO_PAUSE_DELAY = "auto_pause_delay_s";
    private static final String KEY_COUNT_STEPS = "count_steps";
    private static final String KEY_AUDIO_CUES = "audio_cues";
    private static final String KEY_VOICE_COACH = "voice_coach";
    private static final String KEY_OFF_ROUTE = "off_route_alert";
    private static final String KEY_VOICE_NAV = "voice_navigation";

    private final SharedPreferences prefs;

    public SettingsRepository(Context context) {
        long userId = new SessionStore(context).getUserId();
        prefs = context.getApplicationContext()
                .getSharedPreferences("settings_" + userId, Context.MODE_PRIVATE);
    }

    public RecordSettings load() {
        RecordSettings d = new RecordSettings();
        RecordSettings s = new RecordSettings();
        s.keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, d.keepScreenOn);
        s.autoPause = prefs.getBoolean(KEY_AUTO_PAUSE, d.autoPause);
        s.autoPauseDelayS = prefs.getInt(KEY_AUTO_PAUSE_DELAY, d.autoPauseDelayS);
        s.countSteps = prefs.getBoolean(KEY_COUNT_STEPS, d.countSteps);
        s.audioCues = prefs.getBoolean(KEY_AUDIO_CUES, d.audioCues);
        s.voiceCoach = prefs.getBoolean(KEY_VOICE_COACH, d.voiceCoach);
        s.offRouteAlert = prefs.getBoolean(KEY_OFF_ROUTE, d.offRouteAlert);
        s.voiceNavigation = prefs.getBoolean(KEY_VOICE_NAV, d.voiceNavigation);
        return s;
    }

    public void save(RecordSettings s) {
        prefs.edit()
                .putBoolean(KEY_KEEP_SCREEN_ON, s.keepScreenOn)
                .putBoolean(KEY_AUTO_PAUSE, s.autoPause)
                .putInt(KEY_AUTO_PAUSE_DELAY, s.autoPauseDelayS)
                .putBoolean(KEY_COUNT_STEPS, s.countSteps)
                .putBoolean(KEY_AUDIO_CUES, s.audioCues)
                .putBoolean(KEY_VOICE_COACH, s.voiceCoach)
                .putBoolean(KEY_OFF_ROUTE, s.offRouteAlert)
                .putBoolean(KEY_VOICE_NAV, s.voiceNavigation)
                .apply();
    }
}
