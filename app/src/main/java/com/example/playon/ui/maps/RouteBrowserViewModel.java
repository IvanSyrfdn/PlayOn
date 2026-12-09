package com.example.playon.ui.maps;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.example.playon.R;
import com.example.playon.coach.AiCoach;
import com.example.playon.coach.gemini.GeminiClient;
import com.example.playon.data.RouteRepository;
import com.example.playon.data.RouteRequest;
import com.example.playon.data.RunRepository;
import com.example.playon.db.RouteEntity;
import com.example.playon.db.RunEntity;
import com.example.playon.db.TrackPointEntity;
import com.example.playon.domain.RunValidator;
import com.example.playon.domain.TrackSmoother;
import com.example.playon.model.ValidationResult;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.Route;
import com.example.playon.model.RunPlan;
import com.example.playon.service.RunSessionStore;
import com.example.playon.ui.common.Event;
import com.example.playon.ui.route.RouteErrors;

import java.util.ArrayList;
import java.util.List;


/**
 * History, Saved, dan rute terpilih di tab Maps (plan master bagian 3, Task 14). History diambil
 * dari lari selesai yang sama dengan Activities: lari dengan rute memakai rutenya, lari bebas
 * memakai jejaknya.
 */
public class RouteBrowserViewModel extends AndroidViewModel {

    /** Pace acuan kalau belum ada riwayat: 7:00 per km. */
    public static final double DEFAULT_PACE_SEC_PER_KM = 420;
    private static final double MIN_DIST_FOR_PACE_M = 500;

    public static final int KIND_HISTORY = 0;
    public static final int KIND_SAVED = 1;
    public static final int KIND_NEW = 2;

    /** Rute yang sedang ditampilkan menyala di peta beserta kartunya. */
    public static class Selection {
        public int kind;
        public Route route;
        /** Judul cadangan kalau rute belum bernama (misalnya "Lari Pagi · Rab, 9 Des"). */
        public String fallbackTitle;
        public double targetDistM;     // 0 = panjang rute
        public int targetTimeS;
        /** Rute dibuat dari jejak lari bebas, belum tentu ada di tabel routes. */
        public boolean fromTrack;
    }

    private final RunRepository runs;
    private final RouteRepository routes;
    private final LiveData<List<RunEntity>> history;
    private final LiveData<List<RouteEntity>> saved;
    private final MutableLiveData<Selection> selection = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Integer>> message = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> started = new MutableLiveData<>();
    /** Pesan berupa teks (validasi target dari AI search). */
    private final MutableLiveData<Event<String>> textMessage = new MutableLiveData<>();
    @Nullable private RouteRequest call;
    /**
     * Rencana lari yang dikirim "Mulai Lari" dan pilihan asalnya. Keduanya dijaga sinkron:
     * menutup kartu di Maps membatalkan rute di Record, dan membatalkan/mengganti rute di Record
     * (atau lari selesai) menutup kartu di Maps.
     */
    @Nullable private RunPlan sentPlan;
    @Nullable private Selection sentSelection;
    private final Observer<RunPlan> planObserver = this::onStorePlan;
    @Nullable private GeminiClient.Request aiCall;
    private int token;

    public RouteBrowserViewModel(@NonNull Application app) {
        super(app);
        runs = new RunRepository(app);
        routes = new RouteRepository(app);
        history = runs.history();
        saved = routes.savedRoutes();
        RunSessionStore.get().plan().observeForever(planObserver);
    }

    public LiveData<List<RunEntity>> history() {
        return history;
    }

    public LiveData<List<RouteEntity>> saved() {
        return saved;
    }

    public LiveData<Selection> selection() {
        return selection;
    }

    public LiveData<Boolean> loading() {
        return loading;
    }

    public LiveData<Event<Integer>> message() {
        return message;
    }

    public LiveData<Event<String>> textMessage() {
        return textMessage;
    }

    /** Terpicu setelah Mulai Lari mengisi rencana lari. */
    public LiveData<Event<Boolean>> started() {
        return started;
    }

    /** Pace rata-rata semua lari (≥ 500 m), untuk estimasi waktu rute tanpa target. */
    public double averagePaceSecPerKm() {
        List<RunEntity> list = history.getValue();
        double dist = 0;
        long time = 0;
        if (list != null) {
            for (RunEntity r : list) {
                if (r.actualDistM >= MIN_DIST_FOR_PACE_M && r.durationS > 0) {
                    dist += r.actualDistM;
                    time += r.durationS;
                }
            }
        }
        return dist <= 0 ? DEFAULT_PACE_SEC_PER_KM : time / (dist / 1000.0);
    }

    /** Pengguna menutup kartu rute (X atau tombol kembali): rute yang sudah dikirim ke Record ikut batal. */
    public void cancelSelection() {
        Selection s = selection.getValue();
        RunSessionStore store = RunSessionStore.get();
        if (s != null && s == sentSelection && sentPlan != null
                && store.currentPlan() == sentPlan && !store.isActive()) {
            store.setPlan(null);   // onStorePlan menutup kartu
        }
        clearSelection();
    }

    private void onStorePlan(@Nullable RunPlan plan) {
        if (sentPlan == null || plan == sentPlan) {
            return;
        }
        Selection sent = sentSelection;
        sentPlan = null;
        sentSelection = null;
        if (sent != null && selection.getValue() == sent) {
            clearSelection();
        }
    }

    public void clearSelection() {
        token++;
        cancelCall();
        loading.setValue(false);
        selection.setValue(null);
    }

    public void selectRun(RunEntity run, String fallbackTitle) {
        int my = ++token;
        cancelCall();
        loading.setValue(true);
        if (run.routeId != null) {
            routes.getRoute(run.routeId, route -> {
                if (my != token) {
                    return;
                }
                if (route == null || route.points == null || route.points.size() < 2) {
                    selectTrack(run, fallbackTitle, my);
                    return;
                }
                publish(KIND_HISTORY, route, fallbackTitle, 0, false);
            });
        } else {
            selectTrack(run, fallbackTitle, my);
        }
    }

    private void selectTrack(RunEntity run, String fallbackTitle, int my) {
        runs.getPoints(run.id, points -> {
            if (my != token) {
                return;
            }
            Route track = new Route();
            track.points = TrackSmoother.smooth(toGeo(points));
            track.distanceM = run.actualDistM;
            if (track.points.size() < 2) {
                loading.setValue(false);
                message.setValue(new Event<>(R.string.maps_no_track));
                return;
            }
            // Mungkin jejak ini sudah pernah disimpan sebagai rute.
            routes.recordedRoute(track, false, r -> {
                if (my == token) {
                    publish(KIND_HISTORY, r, fallbackTitle, 0, true);
                }
            });
        });
    }

    public void selectSaved(RouteEntity entity) {
        token++;
        cancelCall();
        publish(KIND_SAVED, RouteRepository.toRoute(entity), null, 0, false);
    }

    /**
     * AI search: kalimat bebas diubah jadi target (AiCoach: parser dulu, Gemini kalau perlu),
     * divalidasi, lalu rute dibuat ORS.
     */
    public void search(String text, @Nullable GeoPoint from) {
        int my = ++token;
        cancelCall();
        loading.setValue(true);
        aiCall = AiCoach.parseQuery(text, averagePaceSecPerKm(), r -> {
            aiCall = null;
            if (my != token) {
                return;
            }
            if (!r.query.hasDistance()) {
                loading.setValue(false);
                message.setValue(new Event<>(queryError(r.error)));
                return;
            }
            ValidationResult v = RunValidator.validate(r.query.distanceM, r.query.timeS);
            if (!v.valid) {
                loading.setValue(false);
                textMessage.setValue(new Event<>(v.message));
                return;
            }
            if (v.warning != null) {
                textMessage.setValue(new Event<>(v.warning));
            }
            generate(from, r.query.distanceM, r.query.timeS);
        });
    }

    /** Pesan kalau kalimat tidak menghasilkan jarak: kuota/offline AI, atau contoh input. */
    static int queryError(@Nullable GeminiClient.Error error) {
        if (error == GeminiClient.Error.QUOTA) {
            return R.string.ai_error_quota;
        }
        if (error == GeminiClient.Error.OFFLINE) {
            return R.string.ai_error_offline;
        }
        return R.string.maps_query_unknown;
    }

    /** Tampilkan rute yang sudah ada (misalnya dari saran rute di Beranda). */
    public void showRoute(Route route, int kind, double targetDistM) {
        token++;
        cancelCall();
        publish(kind, route, null, 0, false);
        Selection s = selection.getValue();
        if (s != null) {
            s.targetDistM = targetDistM;
        }
    }

    /** Rute baru dari ORS sesuai target hasil parse search bar. */
    public void generate(@Nullable GeoPoint from, double distM, int timeS) {
        int my = ++token;
        cancelCall();
        if (from == null) {
            message.setValue(new Event<>(R.string.picker_waiting_location));
            return;
        }
        loading.setValue(true);
        call = RouteRepository.generateLoop(from,
                distM, RouteRepository.randomSeed(), result -> {
                    call = null;
                    if (my != token) {
                        return;
                    }
                    if (result.isOk()) {
                        publish(KIND_NEW, result.route, null, timeS, false);
                        Selection made = selection.getValue();
                        if (made != null) {
                            made.targetDistM = distM;
                        }
                    } else {
                        loading.setValue(false);
                        message.setValue(new Event<>(RouteErrors.message(result.error)));
                    }
                });
    }

    private void publish(int kind, Route route, @Nullable String fallbackTitle, int timeS,
                         boolean fromTrack) {
        Selection s = new Selection();
        s.kind = kind;
        s.route = route;
        s.fallbackTitle = fallbackTitle;
        s.targetTimeS = timeS;
        s.fromTrack = fromTrack;
        loading.setValue(false);
        selection.setValue(s);
    }

    /** Simpan rute terpilih ke "Saved" dengan nama dari pengguna. */
    public void save(String name) {
        Selection s = selection.getValue();
        if (s == null) {
            return;
        }
        String source = s.fromTrack ? RouteEntity.SOURCE_RECORDED : RouteEntity.SOURCE_GENERATED;
        routes.save(s.route, name, source, route -> {
            if (selection.getValue() == s) {
                selection.setValue(s);
            }
            message.setValue(new Event<>(R.string.maps_saved));
        });
    }

    public void unsave() {
        Selection s = selection.getValue();
        if (s == null || s.route.id == 0) {
            return;
        }
        routes.unsave(s.route, route -> {
            if (selection.getValue() == s) {
                selection.setValue(s);
            }
            message.setValue(new Event<>(R.string.maps_unsaved));
        });
    }

    /**
     * Mulai Lari: isi rencana lari dengan rute terpilih. Jejak lari bebas dijadikan rute RECORDED
     * dulu, supaya lari baru tercatat memakai rute yang sama.
     */
    public void startRun() {
        Selection s = selection.getValue();
        if (s == null) {
            return;
        }
        if (s.fromTrack && s.route.id == 0) {
            routes.recordedRoute(s.route, true, route -> setPlan(s, route));
        } else {
            setPlan(s, s.route);
        }
    }

    private void setPlan(Selection s, Route route) {
        RunPlan plan = RunPlan.forRoute(route,
                s.targetDistM > 0 ? s.targetDistM : route.distanceM, s.targetTimeS);
        sentPlan = null;   // rencana lama dari Maps diganti; jangan menutup kartu ini
        RunSessionStore.get().setPlan(plan);
        if (RunSessionStore.get().currentPlan() == plan) {
            sentPlan = plan;
            sentSelection = s;
        }
        started.setValue(new Event<>(true));
    }

    private void cancelCall() {
        if (call != null) {
            call.cancel();
            call = null;
        }
        if (aiCall != null) {
            aiCall.cancel();
            aiCall = null;
        }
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

    @Override
    protected void onCleared() {
        RunSessionStore.get().plan().removeObserver(planObserver);
        cancelCall();
        super.onCleared();
    }
}
