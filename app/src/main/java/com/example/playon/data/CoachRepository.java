package com.example.playon.data;

import android.content.Context;

import com.example.playon.db.AppDatabase;
import com.example.playon.db.RunDao;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.RunFacts;
import com.example.playon.domain.RunHistory;
import com.example.playon.model.Split;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Menyiapkan fakta lari dari database untuk {@link com.example.playon.coach.AiCoach}, dan
 * menyimpan evaluasi AI ke {@code runs.aiSummary}. Selalu memakai user yang sedang login.
 */
public class CoachRepository {

    private final RunDao runDao;
    private final SessionStore session;

    public CoachRepository(Context context) {
        runDao = AppDatabase.get(context).runs();
        session = new SessionStore(context);
    }

    /** Fakta sebelum lari untuk rute sepanjang {@code distanceM}. */
    public void preRun(double distanceM, int targetTimeS, Callback<RunFacts.PreRun> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> {
            RunHistory h = history(userId, Long.MAX_VALUE);
            RunFacts.PreRun f = new RunFacts.PreRun();
            f.distanceM = distanceM;
            f.targetTimeS = targetTimeS;
            f.avgPaceSecPerKm = h.avgPaceSecPerKm;
            f.avgDistanceM = h.avgDistanceM;
            f.longestM = h.longestM;
            f.daysSinceLastRun = h.daysSinceLastRun;
            f.hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            return f;
        }, callback);
    }

    /** Fakta setelah lari; pace pembanding hanya dari lari sebelum lari ini. */
    public void postRun(RunEntity run, List<Split> splits, boolean withRoute,
                        Callback<RunFacts.PostRun> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> {
            RunHistory h = history(userId, run.startTs);
            RunFacts.PostRun f = new RunFacts.PostRun();
            f.distanceM = run.actualDistM;
            f.durationS = run.durationS;
            f.targetDistM = run.targetDistM;
            f.targetTimeS = run.targetTimeS;
            for (Split s : splits) {
                f.splitPaces.add(s.paceSecPerKm);
            }
            f.elevGainM = run.elevGainM;
            f.steps = run.steps;
            f.prevAvgPaceSecPerKm = h.avgPaceSecPerKm;
            f.withRoute = withRoute;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(run.startTs);
            f.hourOfDay = c.get(Calendar.HOUR_OF_DAY);
            return f;
        }, callback);
    }

    /** Simpan evaluasi AI supaya Summary lari ini tidak memanggil Gemini lagi. */
    public void saveSummary(long runId, String text) {
        long userId = session.getUserId();
        AppExecutors.db(() -> {
            RunEntity run = runDao.findById(userId, runId);
            if (run != null) {
                run.aiSummary = text;
                runDao.update(run);
            }
        });
    }

    /** Riwayat lari yang dimulai sebelum {@code beforeTs}. */
    private RunHistory history(long userId, long beforeTs) {
        List<RunHistory.Entry> entries = new ArrayList<>();
        for (RunEntity r : runDao.finishedOldestFirst(userId)) {
            if (r.startTs < beforeTs) {
                entries.add(new RunHistory.Entry(r.actualDistM, r.durationS, r.startTs));
            }
        }
        return RunHistory.of(entries, System.currentTimeMillis(), TimeZone.getDefault());
    }
}
