package com.example.playon.data;

import android.content.Context;
import android.content.SharedPreferences;

/** Preferensi tingkat aplikasi (tidak per akun). */
public final class AppPrefs {

    private static final String FILE = "app_prefs";
    private static final String KEY_CONSENT = "consent_given";
    private static final String KEY_MAP_TYPE = "map_type";

    private final SharedPreferences prefs;

    public AppPrefs(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public boolean isConsentGiven() {
        return prefs.getBoolean(KEY_CONSENT, false);
    }

    public void setConsentGiven(boolean given) {
        prefs.edit().putBoolean(KEY_CONSENT, given).apply();
    }

    /** 0 = standar, 1 = satelit (lihat MapTiles). */
    public int getMapType() {
        return prefs.getInt(KEY_MAP_TYPE, 0);
    }

    public void setMapType(int type) {
        prefs.edit().putInt(KEY_MAP_TYPE, type).apply();
    }
}
