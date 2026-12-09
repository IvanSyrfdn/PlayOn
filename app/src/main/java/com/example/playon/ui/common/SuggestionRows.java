package com.example.playon.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;

import com.example.playon.R;
import com.example.playon.domain.RunFormat;
import com.example.playon.model.RouteSuggestion;

import java.util.List;

/** Baris saran rute, dipakai bersama oleh Beranda dan Pilih Rute. */
public final class SuggestionRows {

    /** Aksi saat baris (Beranda) atau tombol Pilih (Pilih Rute) diketuk. */
    public interface OnPick {
        void onPick(RouteSuggestion suggestion);
    }

    private SuggestionRows() {
    }

    /**
     * Isi ulang {@code list} dengan satu baris per saran.
     *
     * @param pickButton true untuk tombol "Pilih" (Pilih Rute), false untuk panah (Beranda)
     */
    public static void render(ViewGroup list, @Nullable List<RouteSuggestion> items,
                              boolean pickButton, OnPick onPick) {
        list.removeAllViews();
        if (items == null) {
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(list.getContext());
        int gap = list.getResources().getDimensionPixelSize(R.dimen.space_md);
        for (int i = 0; i < items.size(); i++) {
            RouteSuggestion s = items.get(i);
            View row = inflater.inflate(R.layout.item_suggestion, list, false);
            bind(row, s, pickButton, onPick);
            // Ref2: satu kartu per saran, berjarak.
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) row.getLayoutParams();
            lp.topMargin = i == 0 ? 0 : gap;
            list.addView(row, lp);
        }
    }

    private static void bind(View row, RouteSuggestion s, boolean pickButton, OnPick onPick) {
        Context c = row.getContext();
        int tag;
        int tagIcon = 0;
        int tagText;
        int tagBg;
        int line;
        String fallback;
        String extra;
        String km = RunFormat.km(s.distanceM());
        switch (s.kind) {
            case FAVORITE:
                tag = R.string.suggest_tag_favorite;
                tagText = R.color.brand;
                tagBg = R.color.brand_soft;
                line = R.color.brand;
                fallback = c.getString(R.string.suggest_title_favorite);
                extra = c.getString(R.string.suggest_uses, s.uses);
                break;
            case KEEP_STREAK:
                tag = R.string.suggest_tag_streak;
                tagIcon = R.drawable.ic_flame;
                tagText = R.color.streak_fire;
                tagBg = R.color.streak_soft;
                line = R.color.streak_fire;
                fallback = c.getString(R.string.suggest_title_streak);
                extra = c.getString(R.string.suggest_easy);
                break;
            default:
                tag = R.string.suggest_tag_level;
                tagIcon = R.drawable.ic_bolt;
                tagText = R.color.ink_inverse;
                tagBg = R.color.ink;
                line = R.color.ink;
                fallback = c.getString(R.string.suggest_title_level);
                extra = c.getString(R.string.suggest_level_up);
                break;
        }
        TextView tagView = row.findViewById(R.id.suggest_tag);
        tagView.setText(tag);
        tagView.setTextColor(ContextCompat.getColor(c, tagText));
        tagView.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c, tagBg)));
        Drawable icon = tagIcon == 0 ? null : AppCompatResources.getDrawable(c, tagIcon);
        if (icon != null) {
            icon = icon.mutate();
            int size = c.getResources().getDimensionPixelSize(R.dimen.tag_icon);
            icon.setBounds(0, 0, size, size);
            icon.setTint(ContextCompat.getColor(c, tagText));
            tagView.setCompoundDrawablePadding(
                    c.getResources().getDimensionPixelSize(R.dimen.space_xs));
        }
        tagView.setCompoundDrawablesRelative(icon, null, null, null);

        RouteThumbView thumb = row.findViewById(R.id.suggest_thumb);
        thumb.setColor(ContextCompat.getColor(c, line));
        thumb.setPoints(s.route == null ? null : s.route.points);

        String name = s.route != null && s.route.name != null && !s.route.name.isEmpty()
                ? s.route.name : fallback;
        ((TextView) row.findViewById(R.id.suggest_title)).setText(name);
        String sub = s.loading
                ? c.getString(R.string.suggest_subtitle_loading, km)
                : c.getString(R.string.suggest_subtitle, km, minutes(c, s.estimatedTimeS), extra);
        ((TextView) row.findViewById(R.id.suggest_subtitle)).setText(sub);

        View pick = row.findViewById(R.id.suggest_pick);
        row.findViewById(R.id.suggest_chevron).setVisibility(pickButton ? View.GONE : View.VISIBLE);
        pick.setVisibility(pickButton ? View.VISIBLE : View.GONE);
        pick.setEnabled(!s.loading);
        pick.setOnClickListener(v -> onPick.onPick(s));
        if (pickButton) {
            row.setClickable(false);
            row.setForeground(null);
        } else {
            row.setOnClickListener(v -> onPick.onPick(s));
        }
    }

    /** "31 mnt" atau "1 j 5 mnt". */
    static String minutes(Context c, int seconds) {
        int min = Math.max(1, Math.round(seconds / 60f));
        if (min < 60) {
            return c.getString(R.string.suggest_minutes, min);
        }
        return c.getString(R.string.suggest_hours, min / 60, min % 60);
    }
}
