package com.example.playon.ui.record;

import android.Manifest;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.hardware.GeomagneticField;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;

import com.example.playon.R;
import com.example.playon.domain.GpsReadiness;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.RunFormat;
import com.example.playon.domain.RunLength;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.RunPlan;
import com.example.playon.model.RunSnapshot;
import com.example.playon.service.RunSessionStore;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.Event;
import com.example.playon.ui.common.LocationSettingsPrompt;
import com.example.playon.ui.map.MapController;
import com.example.playon.ui.map.MapStyles;
import com.example.playon.ui.route.RoutePickerFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/**
 * Layar Record (layar penuh, bottom bar disembunyikan). Sebelum lari: peta, angka nol, tombol
 * Setting, Start, dan Rute. Saat lari: angka berjalan, jejak, tombol Pause/Lanjut dan Selesai.
 * Perekaman sendiri dilakukan RunTrackingService; layar ini hanya menampilkan dan memberi perintah.
 */
public class RecordFragment extends Fragment {

    private static final long UI_TICK_MS = 1000;

    private RecordViewModel vm;
    private MapController map;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView statusChip;
    private TextView liveChip;
    private TextView timeLabel;
    private TextView timeText;
    private TextView paceLabel;
    private TextView paceText;
    private TextView distanceText;
    private View stat3;
    private View stat3Divider;
    private TextView stat3Label;
    private TextView stat3Value;
    private TextView extraText;
    private View pauseBanner;
    private TextView pauseTitle;
    private TextView pauseBody;
    private View pauseNote;
    private View coachCard;
    private TextView coachText;
    private MaterialButton finishButton;
    /** Akurasi lokasi terakhir sebelum lari (meter), untuk chip "GPS SIAP · 8 m". */
    private float preRunAccuracyM = Float.NaN;
    private View closeButton;
    private View idleControls;
    private View runControls;
    private MaterialButton startButton;
    private MaterialButton pauseButton;
    private View routeRow;
    private TextView routeText;
    private View routeRemove;
    private MaterialButton routeAnother;

    /** True selama tab terlihat dan resumed: peta, kompas, dan lokasi aktif. */
    private boolean active;
    private boolean preRunLocation;
    private boolean centeredOnce;
    private RunSessionStore.Status status = RunSessionStore.Status.IDLE;
    @Nullable private RunSnapshot lastSnapshot;
    @Nullable private RunPlan shownPlan;

    private final Observer<Location> locationObserver = this::onPreRunLocation;
    /** Lokasi HP mati: dialog "Aktifkan lokasi". Setelah dinyalakan, lokasi diminta ulang. */
    private final LocationSettingsPrompt locationPrompt =
            new LocationSettingsPrompt(this, this::onLocationTurnedOn);
    private final Observer<Boolean> locationEnabledObserver = on -> {
        if (Boolean.TRUE.equals(on)) {
            onLocationTurnedOn();
        } else {
            renderStartButton();
            renderStatusChip();
        }
    };
    private final Observer<Float> headingObserver = degrees -> map.setHeading(degrees);

    /** Sebelum lari: perbarui tombol Start dan status GPS tiap detik (batas 30 detik). */
    private final Runnable uiTick = new Runnable() {
        @Override
        public void run() {
            if (!active) {
                return;
            }
            if (status == RunSessionStore.Status.IDLE) {
                renderStartButton();
                renderStatusChip();
            }
            handler.postDelayed(this, UI_TICK_MS);
        }
    };

    /** Selama lari, tombol back tidak menutup Record: app hanya dipindah ke belakang. */
    private final OnBackPressedCallback runBackCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            requireActivity().moveTaskToBack(true);
        }
    };

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        if (vm.hasLocationPermission()) {
                            vm.onLocationPermissionGranted();
                            vm.setFollowing(true);
                            if (active) {
                                startPreRunLocation();
                            }
                        } else if (!shouldShowRequestPermissionRationale(
                                Manifest.permission.ACCESS_FINE_LOCATION)) {
                            showPermissionDeniedDialog();
                        } else {
                            toast(R.string.map_location_needed);
                        }
                        renderStartButton();
                        renderStatusChip();
                    });

    /** Izin notifikasi dan aktivitas fisik: apa pun hasilnya, lari tetap dimulai. */
    private final ActivityResultLauncher<String[]> optionalPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> vm.start());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_record, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(RecordViewModel.class);

        statusChip = view.findViewById(R.id.record_status);
        statusChip.setOnClickListener(v -> {
            if (vm.hasLocationPermission() && !vm.isLocationEnabled()) {
                locationPrompt.ask();
            }
        });
        liveChip = view.findViewById(R.id.record_live);
        timeLabel = view.findViewById(R.id.record_time_label);
        timeText = view.findViewById(R.id.record_time);
        paceLabel = view.findViewById(R.id.record_stat2_label);
        paceText = view.findViewById(R.id.record_pace);
        distanceText = view.findViewById(R.id.record_distance);
        stat3 = view.findViewById(R.id.record_stat3);
        stat3Divider = view.findViewById(R.id.record_stat3_divider);
        stat3Label = view.findViewById(R.id.record_stat3_label);
        stat3Value = view.findViewById(R.id.record_stat3_value);
        extraText = view.findViewById(R.id.record_extra);
        pauseBanner = view.findViewById(R.id.record_pause_banner);
        pauseTitle = view.findViewById(R.id.record_pause_title);
        pauseBody = view.findViewById(R.id.record_pause_body);
        pauseNote = view.findViewById(R.id.record_pause_note);
        coachCard = view.findViewById(R.id.record_coach);
        coachText = view.findViewById(R.id.record_coach_text);
        finishButton = view.findViewById(R.id.record_finish);
        closeButton = view.findViewById(R.id.record_close);
        idleControls = view.findViewById(R.id.record_idle_controls);
        runControls = view.findViewById(R.id.record_run_controls);
        startButton = view.findViewById(R.id.record_start);
        pauseButton = view.findViewById(R.id.record_pause);
        routeRow = view.findViewById(R.id.record_route_row);
        routeText = view.findViewById(R.id.record_route_text);
        routeRemove = view.findViewById(R.id.record_route_remove);
        routeAnother = view.findViewById(R.id.record_route_another);

        map = new MapController(requireContext(), view.findViewById(R.id.record_map),
                view.findViewById(R.id.record_attribution), vm.mapType(), savedInstanceState);
        map.setOnUserMoveListener(() -> vm.setFollowing(false));
        map.setOnLoadFailedListener(() -> {
            if (isAdded()) {
                toast(R.string.map_load_failed);
            }
        });

        closeButton.setOnClickListener(v -> Navigator.of(this).closeRecord());
        view.findViewById(R.id.record_layers).setOnClickListener(v -> {
            int type = vm.toggleMapType();
            map.setType(type);
            toast(type == MapStyles.SATELLITE
                    ? R.string.map_type_satellite : R.string.map_type_standard);
        });
        view.findViewById(R.id.record_my_location).setOnClickListener(v -> onMyLocation());
        view.findViewById(R.id.record_settings).setOnClickListener(
                v -> Navigator.of(this).push(new RecordSettingsFragment()));
        view.findViewById(R.id.record_add_route).setOnClickListener(
                v -> Navigator.of(this).push(new RoutePickerFragment()));
        routeAnother.setOnClickListener(v -> vm.anotherRoute());
        routeRemove.setOnClickListener(v -> vm.clearPlan());
        startButton.setOnClickListener(v -> onStartClicked());
        pauseButton.setOnClickListener(v -> {
            if (status == RunSessionStore.Status.PAUSED) {
                vm.resume();
            } else {
                vm.pause();
            }
        });
        finishButton.setOnClickListener(v -> confirmFinish());

        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), runBackCallback);

        vm.status().observe(getViewLifecycleOwner(), this::onStatus);
        vm.snapshot().observe(getViewLifecycleOwner(), this::onSnapshot);
        vm.track().observe(getViewLifecycleOwner(), points -> map.setTrack(points));
        vm.plan().observe(getViewLifecycleOwner(), this::onPlan);
        vm.tip().observe(getViewLifecycleOwner(), t -> renderTip());
        vm.coachLine().observe(getViewLifecycleOwner(), line -> renderPanel());
        view.findViewById(R.id.record_tip_close).setOnClickListener(v -> vm.dismissTip());
        vm.finished().observe(getViewLifecycleOwner(), this::onFinished);
        vm.errors().observe(getViewLifecycleOwner(), e -> {
            Integer res = e == null ? null : e.consume();
            if (res != null) {
                toast(res);
            }
        });
        vm.routeLoading().observe(getViewLifecycleOwner(), loading -> renderRouteRow());
        vm.routeErrors().observe(getViewLifecycleOwner(), e -> {
            Integer res = e == null ? null : e.consume();
            if (res != null) {
                toast(res);
            }
        });
    }

    // ------------------------------------------------------------------ siklus hidup

    @Override
    public void onResume() {
        super.onResume();
        updateActive();
    }

    @Override
    public void onPause() {
        super.onPause();
        updateActive();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        updateActive();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (map != null) {
            map.onSaveInstanceState(outState);
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (map != null) {
            map.onLowMemory();
        }
    }

    @Override
    public void onDestroyView() {
        setActive(false);
        handler.removeCallbacksAndMessages(null);
        map.onDestroy();
        map = null;
        super.onDestroyView();
    }

    private void updateActive() {
        setActive(isResumed() && !isHidden() && getView() != null);
    }

    private void setActive(boolean shouldBeActive) {
        if (shouldBeActive == active) {
            return;
        }
        active = shouldBeActive;
        if (active) {
            map.onStart();
            map.onResume();
            map.retryIfFailed();
            if (vm.heading().isAvailable()) {
                vm.heading().observe(getViewLifecycleOwner(), headingObserver);
            } else {
                map.setHeading(null);
            }
            if (status == RunSessionStore.Status.IDLE) {
                startPreRunLocation();
            }
            handler.removeCallbacks(uiTick);
            handler.post(uiTick);
        } else {
            handler.removeCallbacks(uiTick);
            stopPreRunLocation();
            vm.heading().removeObserver(headingObserver);
            map.onPause();
            map.onStop();
        }
        updateRunWindowState();
    }

    // ------------------------------------------------------------------ lokasi sebelum lari

    private void startPreRunLocation() {
        if (preRunLocation || !vm.hasLocationPermission()) {
            return;
        }
        preRunLocation = true;
        vm.readiness().startWaiting(System.currentTimeMillis());
        vm.location().observe(getViewLifecycleOwner(), locationObserver);
        vm.locationEnabled().observe(getViewLifecycleOwner(), locationEnabledObserver);
        locationPrompt.askOnce();
    }

    /** Lokasi HP baru dinyalakan: hitung ulang batas 30 detik dan minta lokasi lagi. */
    private void onLocationTurnedOn() {
        if (status == RunSessionStore.Status.IDLE && preRunLocation) {
            vm.readiness().startWaiting(System.currentTimeMillis());
            vm.onLocationPermissionGranted();
        }
        renderStartButton();
        renderStatusChip();
    }

    private void stopPreRunLocation() {
        if (preRunLocation) {
            vm.location().removeObserver(locationObserver);
            vm.locationEnabled().removeObserver(locationEnabledObserver);
            preRunLocation = false;
        }
    }

    private void onPreRunLocation(@Nullable Location location) {
        if (location == null || status != RunSessionStore.Status.IDLE) {
            return;
        }
        vm.onPreRunLocation(location);
        preRunAccuracyM = location.hasAccuracy() ? location.getAccuracy() : Float.NaN;
        showUserLocation(location);
        renderStartButton();
        renderStatusChip();
    }

    private void showUserLocation(Location location) {
        map.setUserLocation(location);
        vm.heading().setDeclination(new GeomagneticField(
                (float) location.getLatitude(), (float) location.getLongitude(),
                0f, System.currentTimeMillis()).getDeclination());
        GeoPoint p = new GeoPoint(location.getLatitude(), location.getLongitude());
        if (!centeredOnce) {
            centeredOnce = true;
            map.moveTo(p, MapController.FOLLOW_ZOOM, false);
        } else if (vm.isFollowing()) {
            map.moveTo(p, 0, true);
        }
    }

    private void onMyLocation() {
        if (!vm.hasLocationPermission()) {
            requestLocationPermission();
            return;
        }
        if (!vm.isLocationEnabled()) {
            locationPrompt.ask();
            return;
        }
        vm.setFollowing(true);
        GeoPoint p = map.getUserPosition();
        if (p == null) {
            toast(R.string.map_waiting_location);
            return;
        }
        double zoom = Math.max(map.getZoom(), MapController.FOLLOW_ZOOM - 1);
        map.moveTo(p, zoom, true);
    }

    // ------------------------------------------------------------------ data sesi

    private void onStatus(RunSessionStore.Status s) {
        status = s == null ? RunSessionStore.Status.IDLE : s;
        if (active) {
            if (status == RunSessionStore.Status.IDLE) {
                startPreRunLocation();
            } else {
                stopPreRunLocation();
            }
        }
        renderControls();
        renderStartButton();
        renderStatusChip();
        renderTip();
        updateRunWindowState();
    }

    private void onSnapshot(@Nullable RunSnapshot s) {
        lastSnapshot = s;
        renderPanel();
        if (s != null) {
            if (s.hasLocation) {
                Location l = new Location("playon");
                l.setLatitude(s.lat);
                l.setLongitude(s.lon);
                if (!Float.isNaN(s.accuracyM)) {
                    l.setAccuracy(s.accuracyM);
                }
                l.setTime(System.currentTimeMillis());
                showUserLocation(l);
            }
        }
        renderStatusChip();
    }

    private void onPlan(@Nullable RunPlan plan) {
        vm.onPlanChanged(plan);
        boolean hasRoute = plan != null && plan.hasRoute();
        routeRow.setVisibility(hasRoute && status == RunSessionStore.Status.IDLE
                ? View.VISIBLE : View.GONE);
        if (!hasRoute) {
            map.setRoute(null);
            shownPlan = null;
            return;
        }
        routeText.setText(routeSummary(plan));
        map.setRoute(plan.route.points);
        if (plan != shownPlan && status == RunSessionStore.Status.IDLE) {
            // Rute baru dipilih: tampilkan seluruhnya, di luar tombol atas dan panel bawah.
            vm.setFollowing(false);
            showWholeRoute(plan.route.points);
        }
        shownPlan = plan;
        renderRouteRow();
    }

    /** Kartu saran hanya sebelum lari. Saat muncul atau hilang, rute dipaskan ulang ke ruang peta. */
    private void renderTip() {
        View root = getView();
        if (root == null) {
            return;
        }
        String text = vm.tip().getValue();
        boolean show = text != null && status == RunSessionStore.Status.IDLE;
        View card = root.findViewById(R.id.record_tip);
        boolean changed = (card.getVisibility() == View.VISIBLE) != show;
        if (show) {
            ((TextView) root.findViewById(R.id.record_tip_text)).setText(text);
        }
        card.setVisibility(show ? View.VISIBLE : View.GONE);
        if (changed && shownPlan != null && !vm.isFollowing()
                && status == RunSessionStore.Status.IDLE) {
            showWholeRoute(shownPlan.route.points);
        }
    }

    /** Tunggu tata letak selesai (baris rute baru saja muncul) supaya rute pas di ruang peta. */
    private void showWholeRoute(List<GeoPoint> points) {
        centeredOnce = true;   // posisi pertama tidak boleh menarik kamera dari rute
        View root = requireView();
        View mapView = root.findViewById(R.id.record_map);
        mapView.post(() -> {
            if (map == null || getView() == null) {
                return;
            }
            int edge = getResources().getDimensionPixelSize(R.dimen.space_xxl);
            int mapTop = windowY(mapView);
            View tip = root.findViewById(R.id.record_tip);
            View above = tip.getVisibility() == View.VISIBLE ? tip
                    : root.findViewById(R.id.record_top);
            int top = windowY(above) + above.getHeight() - mapTop + edge;
            map.showAll(points, edge, top, edge, edge, false);
        });
    }

    private static int windowY(View v) {
        int[] loc = new int[2];
        v.getLocationInWindow(loc);
        return loc[1];
    }

    /** Tombol "Rute lain" hanya untuk rute ORS yang belum tersimpan, sebelum lari. */
    private void renderRouteRow() {
        RunPlan plan = shownPlan;
        boolean idle = status == RunSessionStore.Status.IDLE;
        boolean loading = Boolean.TRUE.equals(vm.routeLoading().getValue());
        boolean canRegenerate = idle && plan != null && plan.hasRoute() && plan.route.id == 0;
        routeAnother.setVisibility(canRegenerate ? View.VISIBLE : View.GONE);
        routeAnother.setEnabled(!loading);
        routeRemove.setEnabled(!loading);
        if (loading) {
            routeText.setText(R.string.record_route_loading);
        } else if (plan != null && plan.hasRoute()) {
            routeText.setText(routeSummary(plan));
        }
    }

    private String routeSummary(RunPlan plan) {
        double distM = plan.route.distanceM > 0 ? plan.route.distanceM : plan.targetDistM;
        String text = plan.targetTimeS > 0
                ? getString(R.string.record_route_summary_target, RunFormat.km(distM),
                RunFormat.duration(plan.targetTimeS))
                : getString(R.string.record_route_summary, RunFormat.km(distM));
        // Nama rute (tersimpan atau otomatis dari nama jalan ORS) di depan, kalau ada.
        String name = plan.route.name;
        return name == null || name.isEmpty() ? text : name + " · " + text;
    }

    private void onFinished(@Nullable Event<Long> e) {
        Long runId = e == null ? null : e.consume();
        if (runId != null) {
            Navigator.of(this).openSummary(runId, true);
        }
    }

    // ------------------------------------------------------------------ tampilan

    private void renderControls() {
        boolean idle = status == RunSessionStore.Status.IDLE;
        boolean paused = status == RunSessionStore.Status.PAUSED;
        idleControls.setVisibility(idle ? View.VISIBLE : View.GONE);
        runControls.setVisibility(idle ? View.GONE : View.VISIBLE);
        closeButton.setVisibility(idle ? View.VISIBLE : View.GONE);
        routeRemove.setVisibility(idle ? View.VISIBLE : View.GONE);
        RunPlan plan = shownPlan;
        routeRow.setVisibility(idle && plan != null && plan.hasRoute() ? View.VISIBLE : View.GONE);
        renderRouteRow();
        // Saat dijeda: Lanjut jadi tombol utama (magenta), Selesai jadi navy.
        pauseButton.setText(paused ? R.string.record_resume : R.string.record_pause);
        pauseButton.setIconResource(paused ? R.drawable.ic_start : R.drawable.ic_pause);
        pauseButton.setBackgroundTintList(colors(paused ? R.color.brand : R.color.ink));
        finishButton.setBackgroundTintList(colors(paused ? R.color.ink : R.color.brand));
        renderPanel();
    }

    /** Angka dan kartu di panel bawah untuk keadaan sebelum lari, saat lari, dan dijeda. */
    private void renderPanel() {
        if (timeText == null) {
            return;
        }
        RunSnapshot s = lastSnapshot;
        boolean idle = status == RunSessionStore.Status.IDLE;
        boolean paused = status == RunSessionStore.Status.PAUSED;
        boolean running = !idle && !paused;
        int durationS = s == null || idle ? 0 : s.durationS;
        double avg = s == null || idle ? Double.NaN : s.avgPaceSecPerKm;

        timeLabel.setText(idle ? R.string.record_label_time : paused
                ? R.string.record_label_duration_paused : R.string.record_label_duration);
        timeLabel.setTextColor(color(paused ? R.color.warning_text : R.color.ink_secondary));
        timeText.setText(heroDuration(durationS));
        timeText.setTextColor(color(paused ? R.color.ink_secondary : R.color.ink));

        distanceText.setText(RunFormat.km(s == null || idle ? 0 : s.distanceM));
        distanceText.setTextColor(color(running ? R.color.brand : R.color.ink));

        if (running) {
            paceLabel.setText(R.string.record_label_current_pace);
            paceText.setText(PaceCalculator.format(s == null ? Double.NaN : s.currentPaceSecPerKm));
        } else {
            paceLabel.setText(R.string.record_label_avg_pace);
            paceText.setText(idle
                    ? getString(R.string.record_pace_with_unit, PaceCalculator.format(avg))
                    : PaceCalculator.format(avg));
        }

        stat3.setVisibility(idle ? View.GONE : View.VISIBLE);
        stat3Divider.setVisibility(idle ? View.GONE : View.VISIBLE);
        if (paused) {
            stat3Label.setText(R.string.record_label_segment);
            stat3Value.setText(getString(R.string.record_segment_value,
                    Math.max(1, s == null ? 1 : s.segment)));
            stat3Value.setTextColor(color(R.color.warning_text));
        } else {
            stat3Label.setText(R.string.record_label_avg);
            stat3Value.setText(PaceCalculator.format(avg));
            stat3Value.setTextColor(color(R.color.ink));
        }

        String extra = running && s != null ? extraLine(s) : null;
        extraText.setVisibility(extra == null ? View.GONE : View.VISIBLE);
        extraText.setText(extra);

        pauseBanner.setVisibility(paused ? View.VISIBLE : View.GONE);
        pauseNote.setVisibility(paused ? View.VISIBLE : View.GONE);
        if (paused) {
            boolean auto = s != null && s.autoPaused;
            pauseTitle.setText(auto ? R.string.record_pause_title_auto : R.string.record_pause_title);
            pauseBody.setText(auto
                    ? getString(R.string.record_pause_body_auto, vm.settings().autoPauseDelayS)
                    : getString(R.string.record_pause_body));
        }

        String coach = running ? coachLine() : null;
        coachCard.setVisibility(coach == null ? View.GONE : View.VISIBLE);
        coachText.setText(coach);

        renderLiveChip();
    }

    /** Baris coach terakhir (split per km), atau target pace sebelum km pertama. */
    @Nullable
    private String coachLine() {
        String line = vm.coachLine().getValue();
        if (line != null) {
            return line;
        }
        RunPlan plan = shownPlan;
        if (plan != null && plan.targetTimeS > 0 && plan.targetDistM > 0) {
            double pace = plan.targetTimeS / (plan.targetDistM / 1000.0);
            return getString(R.string.record_coach_target, PaceCalculator.format(pace));
        }
        return null;
    }

    /** "Langkah: 2.520 (164 spm)  ·  Elevasi: +22 m"; langkah hanya kalau dihitung. */
    private String extraLine(RunSnapshot s) {
        String elevation = getString(R.string.record_extra_elevation,
                (int) Math.round(Math.max(0, s.elevGainM)));
        if (s.steps < 0) {
            return elevation;
        }
        String steps = String.format(java.util.Locale.forLanguageTag("id"), "%,d", s.steps);
        String stepText = s.cadenceSpm > 0
                ? getString(R.string.record_extra_steps_cadence, steps, s.cadenceSpm)
                : getString(R.string.record_extra_steps, steps);
        return stepText + getString(R.string.record_extra_separator) + elevation;
    }

    /** "00:00" di bawah satu jam (seperti stopwatch), "1:02:03" setelahnya. */
    private static String heroDuration(int seconds) {
        if (seconds >= 3600) {
            return RunFormat.duration(seconds);
        }
        return String.format(java.util.Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }

    /** Chip navy "MEREKAM · GPS 6 m" di kiri atas selama lari berjalan. */
    private void renderLiveChip() {
        RunSnapshot s = lastSnapshot;
        boolean running = status == RunSessionStore.Status.RUNNING;
        liveChip.setVisibility(running ? View.VISIBLE : View.GONE);
        if (!running) {
            return;
        }
        if (s != null && s.hasLocation && !Float.isNaN(s.accuracyM)) {
            liveChip.setText(getString(R.string.chip_live, Math.round(s.accuracyM)));
        } else {
            liveChip.setText(R.string.chip_live_no_gps);
        }
    }

    private int color(@ColorRes int res) {
        return ContextCompat.getColor(requireContext(), res);
    }

    private ColorStateList colors(@ColorRes int res) {
        return ColorStateList.valueOf(color(res));
    }

    /** Start aktif setelah GPS siap, atau setelah 30 detik menunggu (dengan peringatan). */
    private void renderStartButton() {
        if (status != RunSessionStore.Status.IDLE) {
            return;
        }
        long now = System.currentTimeMillis();
        GpsReadiness r = vm.readiness();
        // Tanpa izin atau lokasi HP mati, Start tetap bisa diketuk untuk memintanya.
        boolean enabled = !vm.hasLocationPermission() || !vm.isLocationEnabled()
                || r.isReady(now) || r.canStartAnyway(now);
        startButton.setEnabled(enabled && vm.hasGpsHardware());
    }

    private void renderStatusChip() {
        long now = System.currentTimeMillis();
        boolean locationOff = vm.hasLocationPermission() && !vm.isLocationEnabled();
        if (status == RunSessionStore.Status.IDLE) {
            if (!vm.hasLocationPermission()) {
                showChip(getString(R.string.chip_gps_off), R.color.error);
            } else if (locationOff) {
                showChip(getString(R.string.chip_location_off), R.color.error);
            } else if (vm.readiness().isReady(now)) {
                showChip(Float.isNaN(preRunAccuracyM) ? getString(R.string.chip_gps_searching)
                        : getString(R.string.chip_gps_ready, Math.round(preRunAccuracyM)),
                        R.color.success);
            } else if (vm.readiness().canStartAnyway(now)) {
                showChip(Float.isNaN(preRunAccuracyM) ? getString(R.string.chip_gps_weak)
                        : getString(R.string.chip_gps_weak_acc, Math.round(preRunAccuracyM)),
                        R.color.warning);
            } else {
                showChip(getString(R.string.chip_gps_searching), R.color.ink_tertiary);
            }
            return;
        }
        RunSnapshot s = lastSnapshot;
        if (locationOff) {
            showChip(getString(R.string.chip_location_off), R.color.error);
        } else if (status == RunSessionStore.Status.PAUSED) {
            statusChip.setVisibility(View.GONE);   // banner jeda sudah menjelaskan
        } else if (s != null && s.offRoute) {
            showChip(getString(R.string.chip_off_route), R.color.error);
        } else if (s == null || !s.gpsReady) {
            showChip(getString(s == null || !s.hasLocation
                    ? R.string.chip_gps_searching : R.string.chip_gps_weak), R.color.warning);
        } else if (vm.settings().autoPause) {
            showChip(getString(R.string.chip_auto_pause, vm.settings().autoPauseDelayS), 0);
        } else {
            statusChip.setVisibility(View.GONE);   // lari lancar: peta dibiarkan bersih
        }
    }

    /** Chip status kanan atas; {@code dotColor} 0 berarti tanpa titik warna. */
    private void showChip(String text, @ColorRes int dotColor) {
        statusChip.setVisibility(View.VISIBLE);
        statusChip.setText(text);
        if (dotColor == 0) {
            TextViewCompat.setCompoundDrawablesRelativeWithIntrinsicBounds(statusChip, 0, 0, 0, 0);
        } else {
            TextViewCompat.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    statusChip, R.drawable.ic_status_dot, 0, 0, 0);
            TextViewCompat.setCompoundDrawableTintList(statusChip, colors(dotColor));
        }
        statusChip.setTextColor(color(dotColor == R.color.error ? R.color.error : R.color.ink));
    }

    /** Layar tetap menyala dan tombol back khusus hanya berlaku selama lari dan tab terlihat. */
    private void updateRunWindowState() {
        boolean running = status != RunSessionStore.Status.IDLE;
        runBackCallback.setEnabled(active && running);
        if (getActivity() == null) {
            return;
        }
        boolean keepOn = active && running && vm.settings().keepScreenOn;
        if (keepOn) {
            requireActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            requireActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    // ------------------------------------------------------------------ aksi

    private void onStartClicked() {
        if (!vm.hasGpsHardware()) {
            toast(R.string.record_no_gps_hardware);
            return;
        }
        if (!vm.hasLocationPermission()) {
            requestLocationPermission();
            return;
        }
        if (!vm.isLocationEnabled()) {
            locationPrompt.ask();
            return;
        }
        long now = System.currentTimeMillis();
        if (vm.readiness().isReady(now)) {
            proceedStart();
        } else if (vm.readiness().canStartAnyway(now)) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.record_weak_gps_title)
                    .setMessage(R.string.record_weak_gps_body)
                    .setPositiveButton(R.string.record_start_anyway, (d, w) -> proceedStart())
                    .setNegativeButton(R.string.record_wait, null)
                    .show();
        }
    }

    private void proceedStart() {
        String[] missing = vm.missingOptionalPermissions();
        vm.markOptionalPermissionsAsked();
        if (missing.length > 0) {
            optionalPermissionLauncher.launch(missing);
        } else {
            vm.start();
        }
    }

    private void confirmFinish() {
        RunSnapshot s = lastSnapshot;
        double dist = s == null ? 0 : s.distanceM;
        long dur = s == null ? 0 : s.durationS;
        if (!RunLength.canSave(dist, dur)) {
            // Terlalu pendek untuk disimpan: hanya bisa lanjut lari atau dibuang.
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.record_too_short_title)
                    .setMessage(getString(R.string.record_too_short_body,
                            RunFormat.km(dist), RunFormat.duration(dur)))
                    .setPositiveButton(R.string.record_discard, (d, w) -> {
                        vm.discard();
                        toast(R.string.record_discarded);
                    })
                    .setNegativeButton(R.string.record_keep_running, null)
                    .show();
            return;
        }
        String body = getString(R.string.record_finish_body,
                RunFormat.km(s == null ? 0 : s.distanceM),
                RunFormat.duration(s == null ? 0 : s.durationS));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.record_finish_title)
                .setMessage(body)
                .setPositiveButton(R.string.record_finish, (d, w) -> vm.finish())
                .setNegativeButton(R.string.record_keep_running, null)
                .setNeutralButton(R.string.record_discard, (d, w) -> confirmDiscard())
                .show();
    }

    private void confirmDiscard() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.record_discard_title)
                .setMessage(R.string.record_discard_body)
                .setPositiveButton(R.string.record_discard, (d, w) -> {
                    vm.discard();
                    toast(R.string.record_discarded);
                })
                .setNegativeButton(R.string.record_keep_running, null)
                .show();
    }

    private void requestLocationPermission() {
        locationPermissionLauncher.launch(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    private void showPermissionDeniedDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.map_location_denied_title)
                .setMessage(R.string.map_location_denied_body)
                .setPositiveButton(R.string.action_open_settings, (d, w) -> startActivity(
                        new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", requireContext().getPackageName(), null))))
                .setNegativeButton(R.string.action_later, null)
                .show();
    }

    private void toast(@StringRes int res) {
        Toast.makeText(requireContext(), res, Toast.LENGTH_SHORT).show();
    }
}
