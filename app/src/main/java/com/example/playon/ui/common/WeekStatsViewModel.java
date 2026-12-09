package com.example.playon.ui.common;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.example.playon.data.RunRepository;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.PeriodStats;

import java.util.List;
import java.util.TimeZone;

/**
 * Statistik minggu berjalan (Senin sampai Minggu) untuk Beranda dan Profil. Panggil
 * {@link #refresh()} setiap layar terlihat, supaya pergantian hari dan minggu ikut terbaca.
 */
public class WeekStatsViewModel extends AndroidViewModel {

    public static final int DAYS = 7;

    /** Statistik minggu ini beserta posisi hari ini. */
    public static class Week {
        public PeriodStats stats;
        public long startMs;
        public int todayIndex;
    }

    private final RunRepository repo;
    private final MediatorLiveData<Week> week = new MediatorLiveData<>();
    private final LiveData<List<RunEntity>> history;
    @Nullable private LiveData<List<RunEntity>> source;
    private long startMs = -1;

    public WeekStatsViewModel(@NonNull Application app) {
        super(app);
        repo = new RunRepository(app);
        history = repo.history();
        refresh();
    }

    public LiveData<Week> week() {
        return week;
    }

    /** Semua lari selesai, terbaru di atas (misalnya untuk jumlah di tombol Activities). */
    public LiveData<List<RunEntity>> history() {
        return history;
    }

    public void refresh() {
        TimeZone tz = TimeZone.getDefault();
        long now = System.currentTimeMillis();
        long start = PeriodStats.weekStart(now, tz);
        if (start != startMs || source == null) {
            if (source != null) {
                week.removeSource(source);
            }
            startMs = start;
            source = repo.runsBetween(start, PeriodStats.addDays(start, DAYS, tz));
            week.addSource(source, this::emit);
        } else {
            emit(source.getValue());
        }
    }

    private void emit(@Nullable List<RunEntity> runs) {
        TimeZone tz = TimeZone.getDefault();
        Week w = new Week();
        w.startMs = startMs;
        w.stats = PeriodStats.of(runs, startMs, DAYS, tz);
        w.todayIndex = PeriodStats.dayIndex(startMs, System.currentTimeMillis(), tz);
        week.setValue(w);
    }
}
