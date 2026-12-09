package com.example.playon.domain;

import java.util.Locale;

/**
 * Aturan form daftar akun. Setiap method mengembalikan pesan error, atau null kalau valid.
 * Username disimpan huruf kecil, jadi "Budi" dan "budi" dianggap sama.
 */
public final class AccountValidator {

    public static final int MIN_PASSWORD = 6;
    public static final int MIN_USERNAME = 3;
    public static final int MAX_USERNAME = 20;
    public static final int MAX_NAME = 40;

    private AccountValidator() {
    }

    public static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    public static String validateName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            return "Isi nama tampilan.";
        }
        if (n.length() > MAX_NAME) {
            return "Nama maksimal " + MAX_NAME + " karakter.";
        }
        return null;
    }

    public static String validateUsername(String username) {
        String u = normalizeUsername(username);
        if (u.length() < MIN_USERNAME || u.length() > MAX_USERNAME) {
            return "Username " + MIN_USERNAME + " sampai " + MAX_USERNAME + " karakter.";
        }
        if (!u.matches("[a-z0-9._]+")) {
            return "Pakai huruf, angka, titik, atau garis bawah saja.";
        }
        return null;
    }

    public static String validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            return "Password minimal " + MIN_PASSWORD + " karakter.";
        }
        return null;
    }
}
