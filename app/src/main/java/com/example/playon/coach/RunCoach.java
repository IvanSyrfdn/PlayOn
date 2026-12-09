package com.example.playon.coach;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.example.playon.R;
import com.example.playon.domain.KmAnnouncer;
import com.example.playon.domain.OffRouteDetector;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.PolylineMatcher;
import com.example.playon.domain.RunFormat;
import com.example.playon.model.RecordSettings;
import com.example.playon.model.RunPlan;
import com.example.playon.service.RunSessionStore;
import com.example.playon.ui.common.RunText;

import java.util.ArrayList;
import java.util.List;

/**
 * Suara dan getar selama lari (plan master bagian 9 dan 10), berbasis aturan tanpa AI:
 * audio cue start/pause/lanjut/selesai, coach per km (dengan selisih pace kalau ada target
 * waktu), dan peringatan keluar rute. Setiap bagian mengikuti toggle di Setting Record.
 * Dipakai oleh RunTrackingService di main thread.
 */
public class RunCoach {

    /** Jeda sebelum mesin TTS dimatikan, supaya kalimat "Lari selesai" sempat dibacakan. */
    private static final long SHUTDOWN_DELAY_MS = 10_000;

    private final Context context;
    private final RecordSettings settings;
    @Nullable private final Speaker speaker;
    private final Haptics haptics;
    private final KmAnnouncer km;
    @Nullable private final PolylineMatcher route;
    private final OffRouteDetector offRoute = new OffRouteDetector();
    @Nullable private final TurnNavigator navigator;

    public RunCoach(Context context, RecordSettings settings, @Nullable RunPlan plan) {
        this.context = context.getApplicationContext();
        this.settings = settings;
        boolean hasRoute = plan != null && plan.hasRoute();
        boolean voice = settings.audioCues || settings.voiceCoach
                || (hasRoute && (settings.offRouteAlert || settings.voiceNavigation));
        speaker = voice ? new Speaker(this.context) : null;
        haptics = new Haptics(this.context);
        double targetPace = plan != null && plan.targetTimeS > 0 && plan.targetDistM > 0
                ? PaceCalculator.targetPaceSecPerKm(plan.targetDistM, plan.targetTimeS)
                : Double.NaN;
        km = new KmAnnouncer(targetPace);
        route = hasRoute ? new PolylineMatcher(plan.route.points) : null;
        navigator = route != null && settings.voiceNavigation && plan.route.steps != null
                && !plan.route.steps.isEmpty()
                ? new TurnNavigator(this.context, plan.route, route) : null;
    }

    // ------------------------------------------------------------------ audio cue

    public void onStart() {
        if (settings.audioCues) {
            say(context.getString(R.string.coach_start));
        }
    }

    public void onPaused(boolean auto) {
        offRoute.onPause();
        if (settings.audioCues) {
            say(context.getString(auto ? R.string.coach_auto_pause : R.string.coach_pause));
        }
    }

    public void onResumed() {
        if (settings.audioCues) {
            say(context.getString(R.string.coach_resume));
        }
    }

    public void onFinish(double distanceM, int durationS) {
        if (settings.audioCues && speaker != null) {
            speaker.sayNow(context.getString(R.string.coach_finish, km(distanceM),
                    duration(durationS)));
        }
    }

    /** Lari yang dipulihkan: jangan umumkan ulang kilometer yang sudah lewat. */
    public void skipTo(double distanceM, int durationS) {
        km.skipTo(distanceM, durationS);
    }

    // ------------------------------------------------------------------ selama lari

    /** Dipanggil tiap detik selama lari berjalan. */
    public void onProgress(double distanceM, int durationS) {
        KmAnnouncer.Split split = km.onProgress(distanceM, durationS);
        if (split == null) {
            return;
        }
        // Teks di layar selalu diperbarui, walau coach suara dimatikan.
        String line = context.getString(R.string.coach_card_km, split.km,
                RunFormat.duration(split.splitS));
        if (split.deviationS != 0) {
            line += " · " + context.getString(split.deviationS > 0
                    ? R.string.coach_card_slow : R.string.coach_card_fast,
                    RunFormat.duration(Math.abs(split.deviationS)));
        }
        RunSessionStore.get().setCoachLine(line);
        if (!settings.voiceCoach) {
            return;
        }
        StringBuilder text = new StringBuilder(context.getString(R.string.coach_km, split.km,
                duration(split.totalS), duration(split.splitS)));
        if (split.deviationS != 0) {
            String diff = duration(Math.abs(split.deviationS));
            text.append(' ').append(context.getString(split.deviationS > 0
                    ? R.string.coach_pace_slow : R.string.coach_pace_fast, diff));
        }
        say(text.toString());
    }

    /**
     * Posisi baru yang lolos filter, saat lari berjalan.
     *
     * @return true kalau sedang keluar rute (untuk chip di layar Record)
     */
    public boolean onLocation(double lat, double lon, long nowMs) {
        if (route == null || route.isEmpty()) {
            return false;
        }
        PolylineMatcher.Match m = route.match(lat, lon);
        OffRouteDetector.Event e = offRoute.update(m.distanceM, nowMs);
        if (settings.offRouteAlert) {
            switch (e) {
                case LEFT_ROUTE:
                    haptics.offRoute();
                    sayNow(context.getString(R.string.coach_off_route));
                    break;
                case STILL_OFF:
                    haptics.offRoute();
                    sayNow(context.getString(R.string.coach_still_off_route));
                    break;
                case BACK_ON_ROUTE:
                    haptics.backOnRoute();
                    say(context.getString(R.string.coach_back_on_route));
                    break;
                default:
                    break;
            }
        }
        // Instruksi belokan hanya selama masih di rute; saat keluar, peringatan yang dibacakan.
        if (navigator != null && !offRoute.isOffRoute()) {
            String instruction = navigator.onLocation(lat, lon);
            if (instruction != null) {
                say(instruction);
            }
        }
        return offRoute.isOffRoute();
    }

    public boolean isOffRoute() {
        return offRoute.isOffRoute();
    }

    /** Lepas mesin TTS setelah kalimat terakhir sempat dibacakan. */
    public void release() {
        Speaker s = speaker;
        if (s != null) {
            new Handler(Looper.getMainLooper()).postDelayed(s::shutdown, SHUTDOWN_DELAY_MS);
        }
    }

    // ------------------------------------------------------------------ teks

    private void say(String text) {
        if (speaker != null) {
            speaker.say(text);
        }
    }

    private void sayNow(String text) {
        if (speaker != null) {
            speaker.sayNow(text);
        }
    }

    /** "5,0" (satu desimal, dibaca "lima koma nol"). */
    static String km(double meters) {
        double floored = Math.floor(meters / 100.0) / 10.0;
        return String.format(RunText.ID, "%.1f", floored);
    }

    /** "1 jam 5 menit 3 detik", bagian bernilai nol dilewati. */
    String duration(int totalSeconds) {
        int s = Math.max(0, totalSeconds);
        int h = s / 3600;
        int m = (s % 3600) / 60;
        int sec = s % 60;
        List<String> parts = new ArrayList<>();
        if (h > 0) {
            parts.add(context.getString(R.string.coach_hours, h));
        }
        if (m > 0) {
            parts.add(context.getString(R.string.coach_minutes, m));
        }
        if (sec > 0 || parts.isEmpty()) {
            parts.add(context.getString(R.string.coach_seconds, sec));
        }
        return String.join(" ", parts);
    }

}
