package com.example.playon.ui.common;

import android.view.View;
import android.widget.TextView;

import androidx.annotation.ColorInt;

import com.example.playon.R;

/** Mengisi layout/view_stat (angka + label) yang dipasang lewat include. */
public final class StatView {

    private StatView() {
    }

    public static void bind(View stat, CharSequence value, CharSequence label) {
        ((TextView) stat.findViewById(R.id.stat_value)).setText(value);
        ((TextView) stat.findViewById(R.id.stat_label)).setText(label);
    }

    public static void setValueColor(View stat, @ColorInt int color) {
        ((TextView) stat.findViewById(R.id.stat_value)).setTextColor(color);
    }

    /** Angka sekunder (baris kedua) memakai ukuran lebih kecil. */
    public static void setValueSize(View stat, float px) {
        ((TextView) stat.findViewById(R.id.stat_value))
                .setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px);
    }
}
