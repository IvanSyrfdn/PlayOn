package com.example.playon.ui.common;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.example.playon.data.RunRepository;
import com.example.playon.data.StreakRepository;
import com.example.playon.domain.StreakCalculator;

/**
 * Streak untuk Beranda dan Profil. Dihitung ulang setiap riwayat lari berubah, dan lewat
 * {@link #refresh()} saat layar terlihat (hari bisa sudah berganti).
 */
public class StreakViewModel extends AndroidViewModel {

    private final StreakRepository repo;
    private final MediatorLiveData<StreakCalculator.Result> streak = new MediatorLiveData<>();
    private boolean repairing;

    public StreakViewModel(@NonNull Application app) {
        super(app);
        repo = new StreakRepository(app);
        streak.addSource(new RunRepository(app).history(), runs -> refresh());
    }

    public LiveData<StreakCalculator.Result> streak() {
        return streak;
    }

    public void refresh() {
        repo.load(streak::setValue);
    }

    /** "Nyalakan lagi". Diabaikan kalau permintaan sebelumnya belum selesai. */
    public void repair() {
        if (repairing) {
            return;
        }
        repairing = true;
        repo.repair(result -> {
            repairing = false;
            streak.setValue(result);
        });
    }
}
