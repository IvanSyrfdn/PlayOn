package com.example.playon.data;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.BuildConfig;
import com.example.playon.data.ors.OrsClient;
import com.example.playon.data.ors.OrsRequest;
import com.example.playon.data.ors.OrsResponse;
import com.example.playon.db.AppDatabase;
import com.example.playon.db.RouteDao;
import com.example.playon.db.RouteEntity;
import com.example.playon.domain.RouteLengthCorrector;
import com.example.playon.domain.RouteNamer;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.Route;
import com.example.playon.model.RouteStep;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import retrofit2.Call;
import retrofit2.Response;

/**
 * Rute: database dan OpenRouteService. Konversi [lon, lat] ORS ke GeoPoint (lat, lon) milik
 * model hanya boleh dilakukan di class ini (plan master bagian 10 dan 14 poin 7).
 */
public class RouteRepository {

    private static final String TAG = "RouteRepository";

    /** Jumlah titik bantu round_trip ORS. Makin banyak, makin bulat bentuk loop-nya. */
    static final int LOOP_POINTS = 3;
    /** Rentang seed ORS. */
    static final int MAX_SEED = 90;

    private static final Random RANDOM = new Random();

    private final RouteDao routeDao;
    private final SessionStore session;

    public RouteRepository(Context context) {
        routeDao = AppDatabase.get(context).routes();
        session = new SessionStore(context);
    }

    // ------------------------------------------------------------------ ORS

    /** Seed acak untuk rute baru. */
    public static int randomSeed() {
        return RANDOM.nextInt(MAX_SEED + 1);
    }

    /** Seed lain untuk "Rute lain", selalu berbeda dari seed sebelumnya. */
    public static int nextSeed(int previous) {
        return (previous + 1 + RANDOM.nextInt(MAX_SEED)) % (MAX_SEED + 1);
    }

    /** Bahasa instruksi belokan yang diminta ke ORS (P2). */
    static final String INSTRUCTION_LANGUAGE = "id";
    /** ORS menolak parameter bahasa (HTTP 400): request berikutnya tanpa bahasa. */
    private static volatile boolean languageRejected;

    /**
     * Minta rute loop dari ORS yang mulai dan selesai di {@code start}. Kalau panjangnya meleset
     * lebih dari 15% dari target, diminta ulang dengan panjang terkoreksi, maksimal 3 kali; kalau
     * masih meleset, dicoba sekali lagi dengan seed lain. Yang paling dekat yang dipakai (lihat
     * {@link RouteLengthCorrector}). Callback dipanggil sekali, di main thread.
     *
     * @return permintaan yang bisa dibatalkan
     */
    public static RouteRequest generateLoop(@NonNull GeoPoint start, double lengthM, int seed,
                                            @NonNull Callback<RouteResult> callback) {
        RouteRequest request = new RouteRequest();
        String key = BuildConfig.ORS_KEY;
        if (key == null || key.trim().isEmpty()) {
            AppExecutors.main(() -> callback.onResult(RouteResult.fail(RouteResult.Error.NO_KEY)));
            return request;
        }
        RouteLengthCorrector corrector = new RouteLengthCorrector(lengthM);
        List<Route> attempts = new ArrayList<>();
        int[] currentSeed = {seed};
        requestOnce(key.trim(), start, corrector.requestM(), seed, request, result -> {
            if (!result.isOk()) {
                // Kegagalan setelah ada hasil: pakai rute terbaik yang sudah ada.
                callback.onResult(attempts.isEmpty() ? result
                        : RouteResult.ok(attempts.get(corrector.bestAttempt())));
                return;
            }
            attempts.add(result.route);
            Log.d(TAG, "ORS percobaan " + attempts.size() + ": target " + Math.round(lengthM)
                    + " m, minta " + Math.round(corrector.requestM()) + " m, seed "
                    + currentSeed[0] + ", dapat " + Math.round(result.route.distanceM) + " m");
            if (corrector.onResult(result.route.distanceM)) {
                if (corrector.changeSeed()) {
                    currentSeed[0] = nextSeed(currentSeed[0]);
                }
                requestOnce(key.trim(), start, corrector.requestM(), currentSeed[0], request, null);
            } else {
                callback.onResult(RouteResult.ok(attempts.get(corrector.bestAttempt())));
            }
        });
        return request;
    }

    /**
     * Satu request ORS. {@code onResult} null berarti pakai callback request sebelumnya (dipakai
     * untuk percobaan ulang); callback disimpan di RouteRequest.
     */
    private static void requestOnce(String key, GeoPoint start, double lengthM, int seed,
                                    RouteRequest request, @Nullable Callback<RouteResult> onResult) {
        if (onResult != null) {
            request.attemptCallback = onResult;
        }
        Callback<RouteResult> cb = request.attemptCallback;
        boolean withLanguage = !languageRejected;
        // ORS: [lon, lat].
        OrsRequest body = OrsRequest.roundTrip(start.getLongitude(), start.getLatitude(),
                Math.round(lengthM), LOOP_POINTS, seed);
        if (withLanguage) {
            body.withLanguage(INSTRUCTION_LANGUAGE);
        }
        Call<OrsResponse> call = OrsClient.get().footWalking(key, body);
        request.setCurrent(call);
        if (request.isCancelled()) {
            return;
        }
        call.enqueue(new retrofit2.Callback<OrsResponse>() {
            @Override
            public void onResponse(@NonNull Call<OrsResponse> c,
                                   @NonNull Response<OrsResponse> response) {
                if (c.isCanceled() || request.isCancelled()) {
                    return;
                }
                if (response.code() == 400 && withLanguage) {
                    // Bahasa "id" belum tentu didukung: ulangi tanpa bahasa.
                    languageRejected = true;
                    requestOnce(key, start, lengthM, seed, request, null);
                    return;
                }
                if (!response.isSuccessful()) {
                    Log.w(TAG, "ORS HTTP " + response.code() + ": " + errorBody(response));
                    cb.onResult(RouteResult.fail(errorForHttp(response.code())));
                    return;
                }
                Route route = fromOrs(response.body());
                if (route == null) {
                    cb.onResult(RouteResult.fail(RouteResult.Error.NOT_FOUND));
                    return;
                }
                route.seed = seed;
                cb.onResult(RouteResult.ok(route));
            }

            @Override
            public void onFailure(@NonNull Call<OrsResponse> c, @NonNull Throwable t) {
                if (!c.isCanceled() && !request.isCancelled()) {
                    Log.w(TAG, "ORS request gagal", t);
                    cb.onResult(RouteResult.fail(t instanceof java.io.IOException
                            ? RouteResult.Error.OFFLINE : RouteResult.Error.FAILED));
                }
            }
        });
    }


    /** Isi pesan error ORS untuk log (tidak berisi key). */
    private static String errorBody(Response<?> response) {
        try (okhttp3.ResponseBody b = response.errorBody()) {
            return b == null ? "" : b.string();
        } catch (java.io.IOException | RuntimeException e) {
            return "";
        }
    }

    static RouteResult.Error errorForHttp(int code) {
        switch (code) {
            case 401:
            case 403:
                return RouteResult.Error.QUOTA;
            case 429:
                return RouteResult.Error.RATE_LIMIT;
            case 404:
                return RouteResult.Error.NOT_FOUND;
            default:
                return RouteResult.Error.FAILED;
        }
    }

    /**
     * Ubah GeoJSON ORS ke Route. Satu-satunya tempat koordinat [lon, lat] dibalik jadi (lat, lon).
     *
     * @return null kalau jawaban tidak berisi garis rute
     */
    @Nullable
    static Route fromOrs(@Nullable OrsResponse res) {
        if (res == null || res.features == null || res.features.isEmpty()) {
            return null;
        }
        OrsResponse.Feature f = res.features.get(0);
        if (f == null || f.geometry == null || f.geometry.coordinates == null
                || f.geometry.coordinates.size() < 2) {
            return null;
        }
        Route route = new Route();
        for (List<Double> c : f.geometry.coordinates) {
            if (c == null || c.size() < 2 || c.get(0) == null || c.get(1) == null) {
                continue;
            }
            route.points.add(new GeoPoint(c.get(1), c.get(0)));   // [lon, lat] → (lat, lon)
        }
        if (route.points.size() < 2) {
            return null;
        }
        if (f.properties != null && f.properties.summary != null
                && f.properties.summary.distance > 0) {
            route.distanceM = f.properties.summary.distance;
        } else {
            route.distanceM = com.example.playon.domain.GeoUtils.pathLengthM(route.points);
        }
        if (f.properties != null && f.properties.segments != null) {
            for (OrsResponse.Segment seg : f.properties.segments) {
                if (seg == null || seg.steps == null) {
                    continue;
                }
                for (OrsResponse.Step s : seg.steps) {
                    RouteStep step = new RouteStep();
                    step.instruction = s.instruction;
                    step.name = s.name;
                    step.distanceM = s.distance;
                    step.type = s.type;
                    step.wayPointIndex = s.wayPoints == null || s.wayPoints.isEmpty()
                            ? 0 : s.wayPoints.get(0);
                    route.steps.add(step);
                }
            }
        }
        route.name = RouteNamer.name(route.steps);
        return route;
    }

    // ------------------------------------------------------------------ database

    /**
     * Simpan rute (belum masuk "Saved") milik user saat ini. Kalau rute dengan sumber dan titik
     * yang sama sudah ada, id-nya yang dipakai, supaya rute saran dari cache yang dipakai berulang
     * tetap satu baris dan terhitung sebagai "Rute favorit". Callback menerima id rute.
     */
    public void insert(Route route, String source, Callback<Long> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> {
            long id = findOrInsert(userId, route, source);
            route.id = id;
            return id;
        }, callback);
    }

    /** Dipanggil di thread database. */
    private long findOrInsert(long userId, Route route, String source) {
        String json = RouteJson.toJson(route.points);
        RouteEntity found = routeDao.findSame(userId, source, json);
        if (found != null) {
            return found.id;
        }
        RouteEntity e = new RouteEntity();
        e.userId = userId;
        e.name = route.name;
        e.pointsJson = json;
        e.distanceM = route.distanceM;
        e.source = source;
        e.saved = false;
        e.createdTs = System.currentTimeMillis();
        return routeDao.insert(e);
    }

    public void getRoute(long routeId, Callback<Route> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> {
            RouteEntity e = routeDao.findById(userId, routeId);
            return e == null ? null : toRoute(e);
        }, callback);
    }

    public LiveData<List<RouteEntity>> savedRoutes() {
        long userId = session.getUserId();
        if (userId == SessionStore.NO_USER) {
            return new MutableLiveData<>(Collections.emptyList());
        }
        return routeDao.observeSaved(userId);
    }

    public void setSaved(long routeId, boolean saved, String name) {
        long userId = session.getUserId();
        AppExecutors.db(() -> routeDao.setSaved(userId, routeId, saved, name));
    }

    /**
     * Rute dari jejak lari bebas: dicari dulu yang titiknya sama persis, supaya menyimpan atau
     * memakai jejak yang sama berkali-kali tidak membuat rute ganda. Kalau {@code create} false
     * dan belum ada, callback menerima rute yang sama dengan id 0.
     */
    public void recordedRoute(Route track, boolean create, Callback<Route> callback) {
        long userId = session.getUserId();
        String json = RouteJson.toJson(track.points);
        AppExecutors.dbThenMain(() -> {
            RouteEntity found = routeDao.findSame(userId, RouteEntity.SOURCE_RECORDED, json);
            if (found != null) {
                Route r = toRoute(found);
                if (r.name == null) {
                    r.name = track.name;
                }
                return r;
            }
            if (!create || userId == SessionStore.NO_USER) {
                return track;
            }
            RouteEntity e = new RouteEntity();
            e.userId = userId;
            e.name = track.name;
            e.pointsJson = json;
            e.distanceM = track.distanceM;
            e.source = RouteEntity.SOURCE_RECORDED;
            e.createdTs = System.currentTimeMillis();
            track.id = routeDao.insert(e);
            return track;
        }, callback);
    }

    /**
     * Simpan ke "Saved" dengan nama. Rute yang belum ada di database (id 0) dimasukkan dulu
     * sebagai {@code source}. Callback menerima rute dengan id dan saved = true.
     */
    public void save(Route route, String name, String source, Callback<Route> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> {
            if (userId == SessionStore.NO_USER) {
                return route;
            }
            if (route.id == 0) {
                route.id = findOrInsert(userId, route, source);
            }
            routeDao.setSaved(userId, route.id, true, name);
            route.name = name;
            route.saved = true;
            return route;
        }, callback);
    }

    /** Keluarkan dari "Saved". Rutenya tetap ada karena bisa dipakai riwayat lari. */
    public void unsave(Route route, Callback<Route> callback) {
        long userId = session.getUserId();
        AppExecutors.dbThenMain(() -> {
            routeDao.setSaved(userId, route.id, false, route.name);
            route.saved = false;
            return route;
        }, callback);
    }

    public void markUsed(long routeId) {
        long userId = session.getUserId();
        long now = System.currentTimeMillis();
        AppExecutors.db(() -> routeDao.markUsed(userId, routeId, now));
    }

    public static Route toRoute(RouteEntity e) {
        Route r = new Route();
        r.id = e.id;
        r.name = e.name;
        r.points = RouteJson.fromJson(e.pointsJson);
        r.distanceM = e.distanceM;
        r.saved = e.saved;
        return r;
    }
}
