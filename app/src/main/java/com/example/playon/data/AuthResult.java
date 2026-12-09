package com.example.playon.data;

/** Hasil daftar/login. Kalau gagal, field menunjuk input yang salah (atau FIELD_NONE). */
public class AuthResult {
    public static final int FIELD_NONE = 0;
    public static final int FIELD_NAME = 1;
    public static final int FIELD_USERNAME = 2;
    public static final int FIELD_PASSWORD = 3;

    public final boolean success;
    public final long userId;
    public final int field;
    public final String message;

    private AuthResult(boolean success, long userId, int field, String message) {
        this.success = success;
        this.userId = userId;
        this.field = field;
        this.message = message;
    }

    public static AuthResult ok(long userId) {
        return new AuthResult(true, userId, FIELD_NONE, null);
    }

    public static AuthResult error(int field, String message) {
        return new AuthResult(false, SessionStore.NO_USER, field, message);
    }
}
