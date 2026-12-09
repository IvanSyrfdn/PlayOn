package com.example.playon.data;

import android.content.Context;

import com.example.playon.db.AppDatabase;
import com.example.playon.db.RunDao;
import com.example.playon.db.StreakRepairDao;
import com.example.playon.db.StreakRepairEntity;
import com.example.playon.domain.StreakCalculator;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Streak milik user yang sedang login: dihitung dari lari selesai dan riwayat pemulihan. */
public class StreakRepository {

    private final RunDao runDao;
    private final StreakRepairDao repairDao;
    private final SessionStore session;

    public StreakRepository(Context context) {
        AppDatabase db = AppDatabase.get(context);
        runDao = db.runs();
        repairDao = db.streakRepairs();
        session = new SessionStore(context);
    }

    /** Hitung ulang streak. Callback menerima null kalau tidak ada user login. */
    public void load(Callback<StreakCalculator.Result> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> compute(userId), callback);
    }

    /**
     * Tombol "Nyalakan lagi": menandai hari putus sebagai aman. Dicek ulang di thread database,
     * jadi tidak bisa dipakai dua kali atau melewati jatah. Callback menerima streak terbaru.
     */
    public void repair(Callback<StreakCalculator.Result> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> {
            StreakCalculator.Result now = compute(userId);
            if (now == null || !now.canRepair()) {
                return now;
            }
            StreakRepairEntity e = new StreakRepairEntity();
            e.userId = userId;
            e.repairedDate = now.repairableDay.toString();
            e.usedTs = System.currentTimeMillis();
            repairDao.insert(e);
            return compute(userId);
        }, callback);
    }

    private StreakCalculator.Result compute(long userId) {
        if (userId == SessionStore.NO_USER) {
            return null;
        }
        ZoneId zone = ZoneId.systemDefault();
        List<StreakCalculator.Repair> repairs = new ArrayList<>();
        for (StreakRepairEntity e : repairDao.forUser(userId)) {
            repairs.add(new StreakCalculator.Repair(LocalDate.parse(e.repairedDate),
                    Instant.ofEpochMilli(e.usedTs).atZone(zone).toLocalDate()));
        }
        return StreakCalculator.compute(
                StreakCalculator.runDays(runDao.finishedOldestFirst(userId), zone),
                repairs, LocalDate.now(zone));
    }
}
