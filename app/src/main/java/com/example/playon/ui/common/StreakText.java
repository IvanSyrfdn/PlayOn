package com.example.playon.ui.common;

import android.content.Context;

import com.example.playon.R;
import com.example.playon.domain.StreakCalculator;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;

/** Teks streak untuk Beranda dan Profil. */
public final class StreakText {

    private StreakText() {
    }

    /** "hari ini", "besok", atau nama hari ("Kamis"). */
    public static String relativeDay(Context context, LocalDate today, LocalDate day) {
        long diff = ChronoUnit.DAYS.between(today, day);
        if (diff == 0) {
            return context.getString(R.string.streak_day_today);
        }
        if (diff == 1) {
            return context.getString(R.string.streak_day_tomorrow);
        }
        return dayName(day);
    }

    /** "Kamis" */
    public static String dayName(LocalDate day) {
        return day.getDayOfWeek().getDisplayName(TextStyle.FULL, RunText.ID);
    }

    /** Pengingat di bawah angka streak. */
    public static String hint(Context context, StreakCalculator.Result s) {
        if (!s.alive) {
            return context.getString(R.string.streak_hint_start);
        }
        String day = relativeDay(context, s.today, s.deadline);
        if (s.ranToday) {
            return context.getString(R.string.streak_hint_done, day);
        }
        if (s.daysLeft() == 0) {
            return context.getString(R.string.streak_hint_today);
        }
        return context.getString(R.string.streak_hint_until, day);
    }
}
