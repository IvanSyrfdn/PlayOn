package com.example.playon.data;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Menyimpan id user yang sedang login, supaya tidak perlu login ulang setiap buka app.
 * Mode tamu tidak disimpan di sini (sengaja tidak diingat antar pembukaan app).
 */
public final class SessionStore {

    public static final long NO_USER = -1;

    private static final String FILE = "session";
    private static final String KEY_USER_ID = "user_id";

    private final SharedPreferences prefs;

    public SessionStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public long getUserId() {
        return prefs.getLong(KEY_USER_ID, NO_USER);
    }

    public boolean isLoggedIn() {
        return getUserId() != NO_USER;
    }

    public void setUserId(long userId) {
        prefs.edit().putLong(KEY_USER_ID, userId).apply();
    }

    public void clear() {
        prefs.edit().remove(KEY_USER_ID).apply();
    }
}
