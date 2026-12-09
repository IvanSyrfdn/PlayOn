package com.example.playon.domain;

/** Membaca angka yang diketik pengguna. Koma dan titik sama-sama diterima sebagai desimal. */
public final class NumberInput {

    private NumberInput() {
    }

    /**
     * "5", "5,5", "5.5", " 10 " → angka. Kosong → {@code emptyValue}. Tidak bisa dibaca → NaN.
     */
    public static double parseDecimal(String text, double emptyValue) {
        if (text == null) {
            return emptyValue;
        }
        String t = text.trim().replace(',', '.');
        if (t.isEmpty()) {
            return emptyValue;
        }
        if (!t.matches("[0-9]*[.]?[0-9]*") || t.equals(".")) {
            return Double.NaN;
        }
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
