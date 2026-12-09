package com.example.playon.data;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.db.AppDatabase;
import com.example.playon.db.RunDao;
import com.example.playon.db.RunEntity;
import com.example.playon.db.TrackPointDao;
import com.example.playon.db.TrackPointEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Akses data lari. Semua baca-tulis memakai userId yang sedang login (dari SessionStore),
 * jadi akun lain tidak pernah bisa membaca data ini.
 */
public class RunRepository {

    private final RunDao runDao;
    private final TrackPointDao pointDao;
    private final SessionStore session;

    public RunRepository(Context context) {
        AppDatabase db = AppDatabase.get(context);
        runDao = db.runs();
        pointDao = db.trackPoints();
        session = new SessionStore(context);
    }

    private long userId() {
        return session.getUserId();
    }

    /** Membuat run baru berstatus RUNNING milik user saat ini. Callback menerima id run. */
    public void startRun(RunEntity run, Callback<Long> callback) {
        long userId = userId();
        run.userId = userId;
        run.status = RunEntity.STATUS_RUNNING;
        AppExecutors.dbThenMain(() -> userId == SessionStore.NO_USER ? -1L : runDao.insert(run),
                callback);
    }

    /** Dipanggil service secara berkala (tiap 10 titik atau 30 detik). */
    public void insertPoints(List<TrackPointEntity> points) {
        if (points == null || points.isEmpty()) {
            return;
        }
        List<TrackPointEntity> copy = new ArrayList<>(points);
        AppExecutors.db(() -> pointDao.insertAll(copy));
    }

    /** Simpan hasil akhir dan ubah status jadi FINISHED. */
    public void finishRun(RunEntity run, Callback<Void> callback) {
        run.status = RunEntity.STATUS_FINISHED;
        AppExecutors.dbThenMain(() -> {
            runDao.update(run);
            return null;
        }, callback);
    }

    public void update(RunEntity run) {
        AppExecutors.db(() -> runDao.update(run));
    }

    /** Riwayat lari selesai milik user saat ini, terbaru di atas. */
    public LiveData<List<RunEntity>> history() {
        long userId = userId();
        if (userId == SessionStore.NO_USER) {
            return new MutableLiveData<>(Collections.emptyList());
        }
        return runDao.observeFinished(userId);
    }

    /** Lari selesai yang dimulai dalam [fromTs, toTs), untuk grafik dan statistik. */
    public LiveData<List<RunEntity>> runsBetween(long fromTs, long toTs) {
        long userId = userId();
        if (userId == SessionStore.NO_USER) {
            return new MutableLiveData<>(Collections.emptyList());
        }
        return runDao.observeFinishedBetween(userId, fromTs, toTs);
    }

    public LiveData<RunEntity> observeRun(long runId) {
        return runDao.observeById(userId(), runId);
    }

    public void getRun(long runId, Callback<RunEntity> callback) {
        long userId = userId();
        AppExecutors.dbThenMain(() -> runDao.findById(userId, runId), callback);
    }

    /** TrackPoint satu run, urut waktu. Kosong kalau run itu bukan milik user saat ini. */
    public void getPoints(long runId, Callback<List<TrackPointEntity>> callback) {
        long userId = userId();
        AppExecutors.dbThenMain(() -> pointDao.forRun(userId, runId), callback);
    }

    /** Semua lari selesai, terlama dulu (untuk streak). */
    public void allFinished(Callback<List<RunEntity>> callback) {
        long userId = userId();
        AppExecutors.dbThenMain(() -> runDao.finishedOldestFirst(userId), callback);
    }

    /** Sesi RUNNING yang tertinggal karena app mati saat lari, atau null. */
    public void findUnfinished(Callback<RunEntity> callback) {
        long userId = userId();
        AppExecutors.dbThenMain(() -> runDao.findRunning(userId), callback);
    }

    /** Hapus run beserta TrackPoint-nya (cascade). */
    public void deleteRun(long runId, Callback<Void> callback) {
        long userId = userId();
        AppExecutors.dbThenMain(() -> {
            runDao.delete(userId, runId);
            return null;
        }, callback);
    }
}
