package com.example.playon.ui.common;

import android.content.Context;

import com.example.playon.R;
import com.example.playon.domain.RunFormat;

/** Isi grafik jarak per hari: label hari, titik yang disorot, dan format chip. */
public final class ChartData {

    /** Skala minimum sumbu y: 1 km, supaya lari pendek tidak tampak memenuhi grafik. */
    public static final double MIN_SCALE_M = 1000;

    private ChartData() {
    }

    public static String[] weekdayLabels(Context context) {
        return context.getResources().getStringArray(R.array.weekday_short);
    }

    /** Hari ini kalau ada lari; kalau tidak, hari dengan jarak terjauh; -1 kalau semua nol. */
    public static int highlight(double[] values, int todayIndex) {
        if (todayIndex >= 0 && todayIndex < values.length && values[todayIndex] > 0) {
            return todayIndex;
        }
        int best = -1;
        for (int i = 0; i < values.length && (todayIndex < 0 || i <= todayIndex); i++) {
            if (values[i] > 0 && (best < 0 || values[i] > values[best])) {
                best = i;
            }
        }
        return best;
    }

    /** "7,0 km" untuk chip, dibulatkan ke bawah sama seperti total. */
    public static String chipKm(double meters) {
        return totalKm(meters) + " km";
    }

    /** "24,8" untuk total besar (satu desimal, dibulatkan ke bawah seperti RunFormat.km). */
    public static String totalKm(double meters) {
        String two = RunFormat.km(meters);   // "24,83"
        return two.substring(0, two.length() - 1);
    }
}
