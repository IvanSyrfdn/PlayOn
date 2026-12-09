package com.example.playon.coach;

import android.content.Context;

import androidx.annotation.Nullable;

import com.example.playon.R;
import com.example.playon.domain.PolylineMatcher;
import com.example.playon.domain.TurnAnnouncer;
import com.example.playon.model.Route;
import com.example.playon.model.RouteStep;

import java.util.List;

/**
 * Navigasi suara belokan per belokan (P2): instruksi ORS dibacakan 100 m dan 20 m sebelum titik
 * belok. Hanya untuk rute ORS yang masih membawa instruksi (rute tersimpan tidak menyimpannya).
 */
class TurnNavigator {

    private final Context context;
    private final List<RouteStep> steps;
    private final PolylineMatcher matcher;
    private final TurnAnnouncer announcer;

    TurnNavigator(Context context, Route route, PolylineMatcher matcher) {
        this.context = context;
        this.steps = route.steps;
        this.matcher = matcher;
        double[] along = new double[steps.size()];
        for (int i = 0; i < steps.size(); i++) {
            along[i] = matcher.alongAt(steps.get(i).wayPointIndex);
        }
        announcer = new TurnAnnouncer(along);
    }

    /** @return kalimat yang perlu dibacakan, atau null */
    @Nullable
    String onLocation(double lat, double lon) {
        PolylineMatcher.Match m = matcher.match(lat, lon, announcer.windowMin(),
                announcer.windowMax());
        if (m == null) {
            return null;
        }
        TurnAnnouncer.Cue cue = announcer.onProgress(m.alongM);
        if (cue == null) {
            return null;
        }
        String instruction = steps.get(cue.step).instruction;
        if (instruction == null || instruction.trim().isEmpty()) {
            return null;
        }
        if (cue.phase == TurnAnnouncer.Phase.EARLY) {
            int meters = (int) (Math.round(cue.distanceM / 10.0) * 10);
            return context.getString(R.string.nav_in_meters, meters,
                    TurnAnnouncer.midSentence(instruction));
        }
        return instruction;
    }
}
