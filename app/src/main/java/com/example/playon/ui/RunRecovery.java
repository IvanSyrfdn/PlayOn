package com.example.playon.ui;

import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.playon.R;
import com.example.playon.data.LocationRepository;
import com.example.playon.data.RunRepository;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.RecoveredRun;
import com.example.playon.domain.RunLength;
import com.example.playon.domain.RunFormat;
import com.example.playon.service.RunSessionStore;
import com.example.playon.service.RunTrackingService;
import com.example.playon.ui.common.RunText;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Pemulihan sesi (Task 17): kalau app dimatikan sistem saat lari, run tertinggal berstatus RUNNING
 * dengan TrackPoint yang sempat tersimpan. Saat app dibuka lagi, pengguna memilih melanjutkan,
 * menyimpan apa adanya, atau membuang.
 */
public final class RunRecovery {

    private RunRecovery() {
    }

    /** Dipanggil setelah masuk ke tab utama sebagai user login. */
    public static void check(AppCompatActivity activity, Navigator nav) {
        if (RunSessionStore.get().isActive()) {
            return;
        }
        RunRepository repo = new RunRepository(activity);
        repo.findUnfinished(run -> {
            if (run == null || activity.isFinishing() || activity.isDestroyed()
                    || RunSessionStore.get().isActive()) {
                return;
            }
            repo.getPoints(run.id, points -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                RecoveredRun rec = RecoveredRun.of(points);
                show(activity, nav, repo, run, rec);
            });
        });
    }

    private static void show(AppCompatActivity activity, Navigator nav, RunRepository repo,
                             RunEntity run, RecoveredRun rec) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.recover_title)
                .setMessage(activity.getString(R.string.recover_body,
                        RunText.shortDate(run.startTs),
                        RunFormat.km(rec.distanceM)))
                .setCancelable(false)
                .setPositiveButton(R.string.recover_continue, (d, w) -> {
                    if (!LocationRepository.hasPermission(activity)) {
                        Toast.makeText(activity, R.string.recover_need_location,
                                Toast.LENGTH_LONG).show();
                        show(activity, nav, repo, run, rec);
                        return;
                    }
                    RunTrackingService.recover(activity, run.id);
                    nav.selectTab(R.id.tab_record);
                })
                .setNegativeButton(R.string.recover_finish, (d, w) -> finish(activity, nav, repo,
                        run, rec))
                .setNeutralButton(R.string.recover_discard, (d, w) ->
                        confirmDiscard(activity, nav, repo, run, rec))
                .show();
    }

    /** Simpan dengan data yang ada: waktu selesai = titik terakhir. */
    private static void finish(AppCompatActivity activity, Navigator nav, RunRepository repo,
                               RunEntity run, RecoveredRun rec) {
        if (rec.track.isEmpty()) {
            repo.deleteRun(run.id, v -> Toast.makeText(activity, R.string.recover_empty,
                    Toast.LENGTH_LONG).show());
            return;
        }
        if (!RunLength.canSave(rec.distanceM, rec.durationS)) {
            repo.deleteRun(run.id, v -> Toast.makeText(activity, R.string.record_too_short_toast,
                    Toast.LENGTH_LONG).show());
            return;
        }
        run.actualDistM = rec.distanceM;
        run.durationS = rec.durationS;
        run.elevGainM = rec.elevGainM;
        run.endTs = rec.lastTs > 0 ? rec.lastTs : run.startTs;
        run.steps = -1;
        repo.finishRun(run, v -> {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                nav.openSummary(run.id, false);
            }
        });
    }

    private static void confirmDiscard(AppCompatActivity activity, Navigator nav,
                                       RunRepository repo, RunEntity run, RecoveredRun rec) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.recover_discard_title)
                .setMessage(R.string.recover_discard_body)
                .setCancelable(false)
                .setPositiveButton(R.string.recover_discard, (d, w) ->
                        repo.deleteRun(run.id, v -> { }))
                .setNegativeButton(R.string.action_back, (d, w) ->
                        show(activity, nav, repo, run, rec))
                .show();
    }
}
