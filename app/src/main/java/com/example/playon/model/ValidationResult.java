package com.example.playon.model;

/** Hasil validasi input. Valid boleh tetap membawa peringatan. */
public class ValidationResult {
    public boolean valid;
    public String message;          // pesan untuk pengguna kalau tidak valid, null kalau valid
    public String warning;          // peringatan tanpa menolak, null kalau tidak ada

    public static ValidationResult ok() {
        ValidationResult r = new ValidationResult();
        r.valid = true;
        return r;
    }

    public static ValidationResult okWithWarning(String warning) {
        ValidationResult r = ok();
        r.warning = warning;
        return r;
    }

    public static ValidationResult invalid(String message) {
        ValidationResult r = new ValidationResult();
        r.valid = false;
        r.message = message;
        return r;
    }
}
