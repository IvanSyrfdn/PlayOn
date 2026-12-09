package com.example.playon.ui.summary;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.coach.AiCoach;
import com.example.playon.coach.gemini.GeminiClient;
import com.example.playon.data.CoachRepository;
import com.example.playon.data.RouteRepository;
import com.example.playon.data.RunRepository;
import com.example.playon.db.RouteEntity;
import com.example.playon.db.RunEntity;
import com.example.playon.db.TrackPointEntity;
import com.example.playon.domain.SplitCalculator;
import com.example.playon.domain.TrackSmoother;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.Route;
import com.example.playon.model.Split;
import com.example.playon.ui.common.Event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Memuat satu lari beserta jejak, rute, dan split-nya. */
public class SummaryViewModel extends AndroidViewModel {

    /** Semua data yang ditampilkan Summary. */
    public static class Data {
        public RunEntity run;
        public List<GeoPoint> track = Collections.emptyList();
        public List<GeoPoint> route = Collections.emptyList();
        public List<Split> splits = Collections.emptyList();
        /** Rute yang bisa disimpan: rute lari ini, atau jejaknya kalau lari bebas. Null kalau terlalu pendek. */
        @Nullable public Route savable;
        /** Savable berasal dari jejak lari bebas (disimpan sebagai RECORDED). */
        public boolean savableFromTrack;
    }

    private final RunRepository runs;
    private final RouteRepository routes;
    private final MutableLiveData<Data> data = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> deleted = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> savedChanged = new MutableLiveData<>();
    private final CoachRepository coach;
    /** Evaluasi sesi (AI atau berbasis aturan); null selama disusun. */
    private final MutableLiveData<String> evaluation = new MutableLiveData<>();
    @Nullable private GeminiClient.Request aiCall;
    private boolean evaluationStarted;
    private long loadedId;

    public SummaryViewModel(@NonNull Application app) {
        super(app);
        runs = new RunRepository(app);
        routes = new RouteRepository(app);
        coach = new CoachRepository(app);
    }

    public LiveData<String> evaluation() {
        return evaluation;
    }

    /** Null sampai data selesai dimuat; Data dengan run null kalau lari tidak ditemukan. */
    public LiveData<Data> data() {
        return data;
    }

    public LiveData<Event<Boolean>> deleted() {
        return deleted;
    }

    public void load(long runId) {
        if (loadedId == runId) {
            return;
        }
        loadedId = runId;
        runs.getRun(runId, run -> {
            Data d = new Data();
            d.run = run;
            if (run == null) {
                data.setValue(d);
                return;
            }
            runs.getPoints(runId, points -> {
                d.splits = SplitCalculator.splits(points);
                d.track = TrackSmoother.smooth(toGeo(points));
                if (run.routeId == null) {
                    loadRecorded(d);
                    return;
                }
                routes.getRoute(run.routeId, route -> {
                    if (route != null && route.points != null && route.points.size() >= 2) {
                        d.route = route.points;
                        d.savable = route;
                        publish(d);
                    } else {
                        loadRecorded(d);
                    }
                });
            });
        });
    }

    /** Lari bebas: jejaknya bisa disimpan sebagai rute; cek apakah sudah pernah disimpan. */
    private void loadRecorded(Data d) {
        if (d.track.size() < 2) {
            publish(d);
            return;
        }
        Route track = new Route();
        track.points = d.track;
        track.distanceM = d.run.actualDistM;
        routes.recordedRoute(track, false, r -> {
            d.savable = r;
            d.savableFromTrack = true;
            publish(d);
        });
    }

    private void publish(Data d) {
        data.setValue(d);
        startEvaluation(d);
    }

    /**
     * Evaluasi sesi: dari runs.aiSummary kalau sudah pernah dibuat AI, kalau belum minta ke
     * Gemini (cadangan berbasis aturan). Hanya jawaban AI yang disimpan, jadi lari yang
     * dievaluasi saat offline dicoba lagi saat Summary-nya dibuka lagi.
     */
    private void startEvaluation(Data d) {
        if (evaluationStarted || d.run == null) {
            return;
        }
        evaluationStarted = true;
        RunEntity run = d.run;
        if (run.aiSummary != null && !run.aiSummary.trim().isEmpty()) {
            evaluation.setValue(run.aiSummary);
            return;
        }
        coach.postRun(run, d.splits, !d.route.isEmpty(), facts ->
                aiCall = AiCoach.runSummary(facts, t -> {
                    aiCall = null;
                    evaluation.setValue(t.text);
                    if (t.fromAi) {
                        run.aiSummary = t.text;
                        coach.saveSummary(run.id, t.text);
                    }
                }));
    }

    @Override
    protected void onCleared() {
        if (aiCall != null) {
            aiCall.cancel();
        }
        super.onCleared();
    }

    public LiveData<Event<Boolean>> savedChanged() {
        return savedChanged;
    }

    public void save(String name) {
        Data d = data.getValue();
        if (d == null || d.savable == null) {
            return;
        }
        String source = d.savableFromTrack ? RouteEntity.SOURCE_RECORDED
                : RouteEntity.SOURCE_GENERATED;
        routes.save(d.savable, name, source, r -> {
            data.setValue(d);
            savedChanged.setValue(new Event<>(true));
        });
    }

    public void unsave() {
        Data d = data.getValue();
        if (d == null || d.savable == null || d.savable.id == 0) {
            return;
        }
        routes.unsave(d.savable, r -> {
            data.setValue(d);
            savedChanged.setValue(new Event<>(false));
        });
    }

    public void delete() {
        if (loadedId <= 0) {
            return;
        }
        runs.deleteRun(loadedId, v -> deleted.setValue(new Event<>(true)));
    }

    private static List<GeoPoint> toGeo(@Nullable List<TrackPointEntity> points) {
        List<GeoPoint> list = new ArrayList<>();
        if (points != null) {
            for (TrackPointEntity p : points) {
                list.add(new GeoPoint(p.lat, p.lon));
            }
        }
        return list;
    }
}
