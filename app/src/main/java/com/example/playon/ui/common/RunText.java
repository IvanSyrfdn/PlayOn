package com.example.playon.ui.common;

import android.content.Context;

import androidx.annotation.StringRes;

import com.example.playon.R;
import com.example.playon.domain.DayPeriod;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Teks tampilan untuk satu lari: judul ("Lari Pagi") dan tanggal berbahasa Indonesia. */
public final class RunText {

    public static final Locale ID = Locale.forLanguageTag("id-ID");

    private RunText() {
    }

    public static String title(Context context, long startTs) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(startTs);
        return context.getString(titleRes(DayPeriod.ofHour(c.get(Calendar.HOUR_OF_DAY))));
    }

    @StringRes
    private static int titleRes(DayPeriod period) {
        switch (period) {
            case MORNING:
                return R.string.run_title_morning;
            case MIDDAY:
                return R.string.run_title_midday;
            case AFTERNOON:
                return R.string.run_title_afternoon;
            default:
                return R.string.run_title_night;
        }
    }

    /** "Rabu, 9 Des 2026 · 06:12" */
    public static String longDate(long ts) {
        return new SimpleDateFormat("EEEE, d MMM yyyy · HH:mm", ID).format(new Date(ts));
    }

    /** "Rab, 9 Des · 06:12" */
    public static String shortDate(long ts) {
        return new SimpleDateFormat("EEE, d MMM · HH:mm", ID).format(new Date(ts));
    }

    /** 5140 → "5.140" */
    public static String count(long n) {
        return NumberFormat.getIntegerInstance(ID).format(n);
    }
}
