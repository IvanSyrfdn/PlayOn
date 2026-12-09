package com.example.playon.ui.record;

import android.Manifest;
import android.app.Application;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.coach.AiCoach;
import com.example.playon.coach.gemini.GeminiClient;
import com.example.playon.data.AppPrefs;
import com.example.playon.data.CoachRepository;
import com.example.playon.data.LocationRepository;
import com.example.playon.data.RouteRepository;
import com.example.playon.data.RouteRequest;
import com.example.playon.data.SettingsRepository;
import com.example.playon.domain.GpsReadiness;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.RecordSettings;
import com.example.playon.model.RunPlan;
import com.example.playon.model.RunSnapshot;
import com.example.playon.sensor.CompassLiveData;
import com.example.playon.sensor.SensorAvailability;
import com.example.playon.service.RunSessionStore;
import com.example.playon.service.RunTrackingService;
import com.example.playon.ui.common.Event;
import com.example.playon.ui.route.RouteErrors;

import java.util.ArrayList;
import java.util.List;


/**
 * State layar Record. Sebelum lari, lokasi diambil dari LocationRepository (untuk peta dan
 * kesiapan GPS). Selama lari, semua angka datang dari RunTrackingService lewat RunSessionStore.
 */
public class RecordViewModel extends AndroidViewModel {

    private final LocationRepository locationRepo;
    private final CompassLiveData compass;
    private final AppPrefs prefs;
    private final SensorAvailability sensors;
    private final RunSessionStore store = RunSessionStore.get();
    private final GpsReadiness readiness = new GpsReadiness();
    private boolean follow = true;
    private boolean optionalPermissionsAsked;
    private final MutableLiveData<Boolean> routeLoading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Integer>> routeErrors = new MutableLiveData<>();
    @Nullable private RouteRequest routeCall;
    /** Saran sebelum lari untuk rencana yang sedang dipilih; null kalau disembunyikan. */
    private final MutableLiveData<String> tip = new MutableLiveData<>();
    @Nullable private GeminiClient.Request tipCall;
    @Nullable private RunPlan tipPlan;
    @Nullable private String dismissedTipKey;
    /** True selama "Rute lain" mengganti rute: kartu saran yang sudah ditutup tetap tertutup. */
    private boolean keepTipDismissed;
    @Nullable private String shownTipKey;

    public RecordViewModel(@NonNull Application app) {
        super(app);
        locationRepo = new LocationRepository(app);
        compass = new CompassLiveData(app);
        prefs = new AppPrefs(app);
        sensors = SensorAvailability.of(app);
    }

    // ------------------------------------------------------------------ peta dan lokasi

    public LiveData<Location> location() {
        return locationRepo.location();
    }

    /** Ringkasan coach terakhir dari sesi lari (kartu "COACH"). */
    public LiveData<String> coachLine() {
        return RunSessionStore.get().coachLine();
    }

    public CompassLiveData heading() {
        return compass;
    }

    public boolean hasLocationPermission() {
        return locationRepo.hasPermission();
    }

    public boolean isLocationEnabled() {
        return locationRepo.isLocationEnabled();
    }

    public LiveData<Boolean> locationEnabled() {
        return locationRepo.locationEnabled();
    }

    public void onLocationPermissionGranted() {
        locationRepo.restart();
    }

    public boolean hasGpsHardware() {
        return sensors.gps;
    }

    public int mapType() {
        return prefs.getMapType();
    }

    public int toggleMapType() {
        int next = prefs.getMapType() == 0 ? 1 : 0;
        prefs.setMapType(next);
        return next;
    }

    public boolean isFollowing() {
        return follow;
    }

    public void setFollowing(boolean follow) {
        this.follow = follow;
    }

    // ------------------------------------------------------------------ kesiapan GPS

    public GpsReadiness readiness() {
        return readiness;
    }

    public void onPreRunLocation(Location location) {
        if (location.hasAccuracy()) {
            readiness.onFix(location.getAccuracy(), location.getTime());
        }
    }

    // ------------------------------------------------------------------ sesi lari

    public LiveData<RunSessionStore.Status> status() {
        return store.status();
    }

    public LiveData<RunSnapshot> snapshot() {
        return store.snapshot();
    }

    public LiveData<List<GeoPoint>> track() {
        return store.track();
    }

    public LiveData<RunPlan> plan() {
        return store.plan();
    }

    public LiveData<Event<Long>> finished() {
        return store.finished();
    }

    public LiveData<Event<Integer>> errors() {
        return store.errors();
    }

    public boolean isActive() {
        return store.isActive();
    }

    public void clearPlan() {
        store.setPlan(null);
    }

    // ------------------------------------------------------------------ rute lain

    public LiveData<Boolean> routeLoading() {
        return routeLoading;
    }

    public LiveData<Event<Integer>> routeErrors() {
        return routeErrors;
    }

    /**
     * "Rute lain": minta ORS membuat ulang rute dengan seed baru dari titik mulai yang sama.
     * Hanya untuk rute hasil ORS yang belum tersimpan.
     */
    public void anotherRoute() {
        RunPlan plan = store.currentPlan();
        if (plan == null || !plan.hasRoute() || Boolean.TRUE.equals(routeLoading.getValue())
                || store.isActive()) {
            return;
        }
        double length = plan.targetDistM > 0 ? plan.targetDistM : plan.route.distanceM;
        GeoPoint start = plan.route.points.get(0);
        routeLoading.setValue(true);
        routeCall = RouteRepository.generateLoop(start, length,
                RouteRepository.nextSeed(plan.route.seed), result -> {
                    routeCall = null;
                    routeLoading.setValue(false);
                    if (result.isOk()) {
                        keepTipDismissed = true;
                        store.setPlan(RunPlan.forRoute(result.route, plan.targetDistM,
                                plan.targetTimeS));
                        keepTipDismissed = false;
                    } else {
                        routeErrors.setValue(new Event<>(RouteErrors.message(result.error)));
                    }
                });
    }

    // ------------------------------------------------------------------ saran sebelum lari

    public LiveData<String> tip() {
        return tip;
    }

    /**
     * Rencana lari berganti: minta saran untuk rute baru (Gemini, cadangan berbasis aturan).
     * Saran untuk target yang sama tidak diminta ulang, termasuk setelah "Rute lain".
     * Kartu yang ditutup hanya tertutup untuk rute itu (dan "Rute lain"-nya); memilih rute lagi
     * dari Pilih Rute, Maps, atau Beranda menampilkannya lagi dari cache.
     */
    public void onPlanChanged(@Nullable RunPlan plan) {
        if (plan == tipPlan) {
            return;
        }
        tipPlan = plan;
        if (!keepTipDismissed) {
            dismissedTipKey = null;
        }
        if (tipCall != null) {
            tipCall.cancel();
            tipCall = null;
        }
        if (plan == null || !plan.hasRoute() || store.isActive()
                || tipKey(plan).equals(dismissedTipKey)) {
            tip.setValue(null);
            return;
        }
        String key = tipKey(plan);
        if (!key.equals(shownTipKey)) {
            tip.setValue(null);   // Kartu muncul lagi setelah saran untuk target baru siap.
            shownTipKey = null;
        }
        new CoachRepository(getApplication()).preRun(tipDistance(plan), plan.targetTimeS, facts -> {
            if (tipPlan != plan) {
                return;
            }
            tipCall = AiCoach.preRunTip(facts, t -> {
                tipCall = null;
                if (tipPlan == plan && !store.isActive()) {
                    shownTipKey = key;
                    tip.setValue(t.text);
                }
            });
        });
    }

    public void dismissTip() {
        if (tipPlan != null) {
            dismissedTipKey = tipKey(tipPlan);
        }
        shownTipKey = null;
        tip.setValue(null);
    }

    /** Target jarak dipakai (bukan panjang rute asli), supaya "Rute lain" memakai saran yang sama. */
    private static double tipDistance(RunPlan plan) {
        return plan.targetDistM > 0 ? plan.targetDistM : plan.route.distanceM;
    }

    private static String tipKey(RunPlan plan) {
        return Math.round(tipDistance(plan) / 100.0) + "/" + plan.targetTimeS;
    }

    @Override
    protected void onCleared() {
        if (routeCall != null) {
            routeCall.cancel();
        }
        if (tipCall != null) {
            tipCall.cancel();
        }
        super.onCleared();
    }

    /** Setting dibaca ulang setiap kali, karena bisa diubah di layar Setting atau user berganti. */
    public RecordSettings settings() {
        return new SettingsRepository(getApplication()).load();
    }

    /**
     * Izin tambahan yang sebaiknya diminta sebelum Start: notifikasi (supaya angka tampil di
     * notifikasi) dan aktivitas fisik (kalau langkah dihitung). Hanya ditanyakan sekali per layar.
     */
    public String[] missingOptionalPermissions() {
        if (optionalPermissionsAsked) {
            return new String[0];
        }
        List<String> list = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
            list.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && sensors.stepCounter
                && settings().countSteps
                && !granted(Manifest.permission.ACTIVITY_RECOGNITION)) {
            list.add(Manifest.permission.ACTIVITY_RECOGNITION);
        }
        return list.toArray(new String[0]);
    }

    public void markOptionalPermissionsAsked() {
        optionalPermissionsAsked = true;
    }

    private boolean granted(String permission) {
        return ContextCompat.checkSelfPermission(getApplication(), permission)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void start() {
        follow = true;
        RunTrackingService.start(getApplication());
    }

    public void pause() {
        RunTrackingService.send(getApplication(), RunTrackingService.ACTION_PAUSE);
    }

    public void resume() {
        RunTrackingService.send(getApplication(), RunTrackingService.ACTION_RESUME);
    }

    public void finish() {
        RunTrackingService.send(getApplication(), RunTrackingService.ACTION_FINISH);
    }

    public void discard() {
        RunTrackingService.send(getApplication(), RunTrackingService.ACTION_DISCARD);
    }
}
