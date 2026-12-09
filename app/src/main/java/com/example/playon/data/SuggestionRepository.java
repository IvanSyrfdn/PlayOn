package com.example.playon.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.db.AppDatabase;
import com.example.playon.db.RouteDao;
import com.example.playon.db.RouteEntity;
import com.example.playon.db.RouteUse;
import com.example.playon.db.RunDao;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.GeoUtils;
import com.example.playon.domain.RouteSuggester;
import com.example.playon.domain.RunHistory;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.Route;
import com.example.playon.model.RouteSuggestion;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Saran rute untuk Beranda dan Pilih Rute (plan master bagian 10, tanpa Gemini). "Rute favorit"
 * dari database; "Jaga streak" dan "Naik level" berupa rute loop ORS yang dibuat dari posisi
 * pengguna dan di-cache per hari (SharedPreferences {@code suggest_<userId>}), supaya kuota ORS
 * tidak terpakai setiap Beranda dibuka. Satu instance untuk seluruh app, jadi Beranda dan Pilih
 * Rute berbagi hasil dan request yang sedang berjalan.
 */
public final class SuggestionRepository {

    /** Cache dipakai lagi selama posisi awal tidak bergeser lebih dari ini. */
    static final double CACHE_RADIUS_M = 500;
    /** Setelah gagal membuat rute, jangan coba lagi sebelum jeda ini. */
    static final long RETRY_AFTER_MS = 5 * 60_000L;
    /** "Naik level" yang tidak lebih panjang dari "Jaga streak" dibuat ulang sekali (seed lain). */
    static final int LEVEL_UP_RETRIES = 1;

    private static volatile SuggestionRepository instance;

    private final Context app;
    private final SessionStore session;
    private final RunDao runDao;
    private final RouteDao routeDao;
    private final MutableLiveData<List<RouteSuggestion>> live = new MutableLiveData<>();

    private long loadedUser = SessionStore.NO_USER;
    @Nullable private RouteRequest inFlight;
    private long lastFailureMs = -RETRY_AFTER_MS;
    private int levelUpRetries;
    /** Pace rata-rata pengguna dari pemuatan terakhir, untuk estimasi waktu. */
    private volatile double pace = Double.NaN;

    private SuggestionRepository(Context context) {
        app = context.getApplicationContext();
        session = new SessionStore(app);
        AppDatabase db = AppDatabase.get(app);
        runDao = db.runs();
        routeDao = db.routes();
    }

    public static SuggestionRepository get(Context context) {
        if (instance == null) {
            synchronized (SuggestionRepository.class) {
                if (instance == null) {
                    instance = new SuggestionRepository(context);
                }
            }
        }
        return instance;
    }

    /** Daftar saran; null sampai pertama kali dimuat. */
    public LiveData<List<RouteSuggestion>> suggestions() {
        return live;
    }

    /**
     * Muat ulang dari database dan cache. Kalau {@code position} ada, rute loop yang belum ada
     * dibuat lewat ORS satu per satu. Dipanggil di main thread.
     */
    public void refresh(@Nullable GeoPoint position) {
        long userId = session.getUserId();
        if (userId != loadedUser) {
            cancel();
            live.setValue(null);
            loadedUser = userId;
        }
        if (userId == SessionStore.NO_USER) {
            live.setValue(Collections.emptyList());
            return;
        }
        if (inFlight != null) {
            return;   // Rute sedang dibuat; hasilnya akan memperbarui daftar.
        }
        AppExecutors.dbThenMain(() -> load(userId, position), list -> {
            if (userId != session.getUserId()) {
                return;
            }
            levelUpRetries = 0;
            RouteSuggestion level = tooShortLevelUp(list);
            if (level != null) {
                level.route = null;   // Cache lama: dibuat ulang.
            }
            live.setValue(list);
            generateMissing(userId, list, position);
        });
    }

    private List<RouteSuggestion> load(long userId, @Nullable GeoPoint position) {
        List<RunEntity> runs = runDao.finishedOldestFirst(userId);
        List<RunHistory.Entry> entries = new ArrayList<>();
        List<Double> newestFirst = new ArrayList<>();
        for (int i = runs.size() - 1; i >= 0; i--) {
            RunEntity r = runs.get(i);
            entries.add(new RunHistory.Entry(r.actualDistM, r.durationS, r.startTs));
            newestFirst.add(r.actualDistM);
        }
        RunHistory history = RunHistory.of(entries, System.currentTimeMillis(), TimeZone.getDefault());
        double pace = history.avgPaceSecPerKm;
        this.pace = pace;
        double avg = RouteSuggester.averageM(newestFirst);

        List<RouteSuggestion> list = new ArrayList<>();
        RouteUse use = runDao.favoriteRoute(userId);
        if (use != null) {
            RouteEntity e = routeDao.findById(userId, use.routeId);
            if (e != null) {
                Route route = RouteRepository.toRoute(e);
                if (route.points.size() >= 2) {
                    RouteSuggestion s = new RouteSuggestion();
                    s.kind = RouteSuggestion.Kind.FAVORITE;
                    s.route = route;
                    s.targetDistM = route.distanceM;
                    s.uses = use.uses;
                    s.estimatedTimeS = RouteSuggester.estimateTimeS(route.distanceM, pace);
                    list.add(s);
                }
            }
        }
        list.add(loop(userId, RouteSuggestion.Kind.KEEP_STREAK, RouteSuggester.keepStreakM(avg),
                pace, position));
        double levelM = RouteSuggester.levelUpM(avg);
        if (!hiddenToday(userId, RouteSuggestion.Kind.LEVEL_UP, levelM, position)) {
            list.add(loop(userId, RouteSuggestion.Kind.LEVEL_UP, levelM, pace, position));
        }
        return list;
    }

    private RouteSuggestion loop(long userId, RouteSuggestion.Kind kind, double targetM, double pace,
                                 @Nullable GeoPoint position) {
        RouteSuggestion s = new RouteSuggestion();
        s.kind = kind;
        s.targetDistM = targetM;
        s.route = cached(userId, kind, targetM, position);
        s.estimatedTimeS = RouteSuggester.estimateTimeS(s.distanceM(), pace);
        return s;
    }

    /** Buat rute loop yang belum ada, satu per satu (ORS 40 request per menit). */
    private void generateMissing(long userId, List<RouteSuggestion> list, @Nullable GeoPoint position) {
        if (position == null
                || SystemClock.elapsedRealtime() - lastFailureMs < RETRY_AFTER_MS) {
            return;
        }
        RouteSuggestion next = null;
        for (RouteSuggestion s : list) {
            if (s.kind != RouteSuggestion.Kind.FAVORITE && s.route == null) {
                next = s;
                break;
            }
        }
        if (next == null) {
            return;
        }
        RouteSuggestion target = next;
        target.loading = true;
        live.setValue(list);
        inFlight = RouteRepository.generateLoop(position, target.targetDistM,
                RouteRepository.randomSeed(), result -> {
                    inFlight = null;
                    target.loading = false;
                    if (userId != session.getUserId() || live.getValue() != list) {
                        return;
                    }
                    if (!result.isOk()) {
                        lastFailureMs = SystemClock.elapsedRealtime();
                        live.setValue(list);
                        return;
                    }
                    target.route = result.route;
                    target.estimatedTimeS = RouteSuggester.estimateTimeS(target.distanceM(), pace);
                    RouteSuggestion level = tooShortLevelUp(list);
                    if (level == target) {
                        target.route = null;
                        if (levelUpRetries < LEVEL_UP_RETRIES) {
                            levelUpRetries++;
                        } else {
                            // Tetap tidak lebih panjang: sembunyikan "Naik level" hari ini.
                            list.remove(target);
                            hide(userId, target.kind, target.targetDistM, position);
                        }
                    } else {
                        if (level != null) {
                            level.route = null;   // "Jaga streak" baru: "Naik level" dibuat ulang.
                        }
                        store(userId, target.kind, target.targetDistM, position, result.route);
                    }
                    live.setValue(list);
                    generateMissing(userId, list, position);
                });
    }

    /**
     * Saran "Naik level" kalau rutenya tidak lebih panjang dari rute "Jaga streak" (panjang rute
     * ORS bisa meleset jauh dari target), atau null kalau pasangan saran wajar.
     */
    @Nullable
    private static RouteSuggestion tooShortLevelUp(List<RouteSuggestion> list) {
        RouteSuggestion streak = null;
        RouteSuggestion level = null;
        for (RouteSuggestion s : list) {
            if (s.kind == RouteSuggestion.Kind.KEEP_STREAK) {
                streak = s;
            } else if (s.kind == RouteSuggestion.Kind.LEVEL_UP) {
                level = s;
            }
        }
        if (streak == null || level == null || streak.route == null || level.route == null) {
            return null;
        }
        return RouteSuggester.levelUpIsLonger(streak.route.distanceM, level.route.distanceM)
                ? null : level;
    }

    private void cancel() {
        if (inFlight != null) {
            inFlight.cancel();
            inFlight = null;
        }
    }

    // ------------------------------------------------------------------ cache per hari

    private SharedPreferences prefs(long userId) {
        return app.getSharedPreferences("suggest_" + userId, Context.MODE_PRIVATE);
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    /** Cache untuk saran ini masih berlaku: hari, target, dan posisi awal yang sama. */
    private boolean cacheValid(SharedPreferences p, String k, double targetM,
                               @Nullable GeoPoint position) {
        if (!today().equals(p.getString(k + "_day", null))
                || Math.round(targetM) != p.getLong(k + "_target", -1)) {
            return false;
        }
        double lat = Double.longBitsToDouble(p.getLong(k + "_lat", 0));
        double lon = Double.longBitsToDouble(p.getLong(k + "_lon", 0));
        return position == null || GeoUtils.haversineM(lat, lon,
                position.getLatitude(), position.getLongitude()) <= CACHE_RADIUS_M;
    }

    private boolean hiddenToday(long userId, RouteSuggestion.Kind kind, double targetM,
                                @Nullable GeoPoint position) {
        SharedPreferences p = prefs(userId);
        String k = kind.name();
        return p.getBoolean(k + "_hidden", false) && cacheValid(p, k, targetM, position);
    }

    @Nullable
    private Route cached(long userId, RouteSuggestion.Kind kind, double targetM,
                         @Nullable GeoPoint position) {
        SharedPreferences p = prefs(userId);
        String k = kind.name();
        if (p.getBoolean(k + "_hidden", false) || !cacheValid(p, k, targetM, position)) {
            return null;
        }
        List<GeoPoint> points = RouteJson.fromJson(p.getString(k + "_points", null));
        if (points == null || points.size() < 2) {
            return null;
        }
        Route r = new Route();
        r.points = points;
        r.name = p.getString(k + "_name", null);
        r.distanceM = Double.longBitsToDouble(p.getLong(k + "_dist", 0));
        r.seed = p.getInt(k + "_seed", 0);
        return r;
    }

    private void store(long userId, RouteSuggestion.Kind kind, double targetM, GeoPoint start,
                       Route route) {
        String k = kind.name();
        prefs(userId).edit()
                .putString(k + "_day", today())
                .putLong(k + "_target", Math.round(targetM))
                .putLong(k + "_lat", Double.doubleToRawLongBits(start.getLatitude()))
                .putLong(k + "_lon", Double.doubleToRawLongBits(start.getLongitude()))
                .putString(k + "_points", RouteJson.toJson(route.points))
                .putString(k + "_name", route.name)
                .putLong(k + "_dist", Double.doubleToRawLongBits(route.distanceM))
                .putInt(k + "_seed", route.seed)
                .putBoolean(k + "_hidden", false)
                .apply();
    }

    /** Saran ini tidak ditampilkan lagi hari ini (selama target dan posisi awal sama). */
    private void hide(long userId, RouteSuggestion.Kind kind, double targetM, GeoPoint start) {
        String k = kind.name();
        prefs(userId).edit()
                .putString(k + "_day", today())
                .putLong(k + "_target", Math.round(targetM))
                .putLong(k + "_lat", Double.doubleToRawLongBits(start.getLatitude()))
                .putLong(k + "_lon", Double.doubleToRawLongBits(start.getLongitude()))
                .remove(k + "_points")
                .putBoolean(k + "_hidden", true)
                .apply();
    }
}
