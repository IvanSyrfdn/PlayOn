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
import com.example.playon.model.GeoPoint;
import com.example.playon.model.RunPlan;
import com.example.playon.model.RunSnapshot;
import com.example.playon.service.RunSessionStore;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.Event;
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
    private TextView timeText;
    private TextView paceText;
    private TextView distanceText;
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
        timeText = view.findViewById(R.id.record_time);
        paceText = view.findViewById(R.id.record_pace);
        distanceText = view.findViewById(R.id.record_distance);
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
        view.findViewById(R.id.record_finish).setOnClickListener(v -> confirmFinish());

        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), runBackCallback);

        vm.status().observe(getViewLifecycleOwner(), this::onStatus);
        vm.snapshot().observe(getViewLifecycleOwner(), this::onSnapshot);
        vm.track().observe(getViewLifecycleOwner(), points -> map.setTrack(points));
        vm.plan().observe(getViewLifecycleOwner(), this::onPlan);
        vm.tip().observe(getViewLifecycleOwner(), t -> renderTip());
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
    }

    private void stopPreRunLocation() {
        if (preRunLocation) {
            vm.location().removeObserver(locationObserver);
            preRunLocation = false;
        }
    }

    private void onPreRunLocation(@Nullable Location location) {
        if (location == null || status != RunSessionStore.Status.IDLE) {
            return;
        }
        vm.onPreRunLocation(location);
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
        if (s == null) {
            timeText.setText(RunFormat.duration(0));
            paceText.setText(PaceCalculator.format(Double.NaN));
            distanceText.setText(RunFormat.km(0));
        } else {
            timeText.setText(RunFormat.duration(s.durationS));
            paceText.setText(PaceCalculator.format(s.avgPaceSecPerKm));
            distanceText.setText(RunFormat.km(s.distanceM));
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
        routeRow.setVisibility(hasRoute ? View.VISIBLE : View.GONE);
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

    /** Tunggu panel terukur (baris rute baru saja muncul) supaya rute tidak tertutup panel. */
    private void showWholeRoute(List<GeoPoint> points) {
        View root = requireView();
        View panel = root.findViewById(R.id.record_panel);
        panel.post(() -> {
            if (map == null || getView() == null) {
                return;
            }
            int edge = getResources().getDimensionPixelSize(R.dimen.space_xxl);
            View mapView = root.findViewById(R.id.record_map);
            int mapTop = windowY(mapView);
            int mapBottom = mapTop + mapView.getHeight();
            View close = root.findViewById(R.id.record_close);
            int top = windowY(close) + close.getHeight() - mapTop + edge;
            View tip = root.findViewById(R.id.record_tip);
            View above = tip.getVisibility() == View.VISIBLE ? tip : panel;
            int bottom = Math.max(0, mapBottom - windowY(above)) + edge;
            map.showAll(points, edge, top, edge, bottom, false);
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
        renderRouteRow();
        pauseButton.setText(paused ? R.string.record_resume : R.string.record_pause);
        pauseButton.setIconResource(paused ? R.drawable.ic_play : R.drawable.ic_pause);
    }

    /** Start aktif setelah GPS siap, atau setelah 30 detik menunggu (dengan peringatan). */
    private void renderStartButton() {
        if (status != RunSessionStore.Status.IDLE) {
            return;
        }
        long now = System.currentTimeMillis();
        GpsReadiness r = vm.readiness();
        boolean enabled = !vm.hasLocationPermission() || r.isReady(now) || r.canStartAnyway(now);
        startButton.setEnabled(enabled && vm.hasGpsHardware());
    }

    private void renderStatusChip() {
        long now = System.currentTimeMillis();
        if (status == RunSessionStore.Status.IDLE) {
            if (!vm.hasLocationPermission()) {
                showChip(R.string.record_gps_off, R.color.error);
            } else if (vm.readiness().isReady(now)) {
                showChip(R.string.record_gps_ready, R.color.success);
            } else if (vm.readiness().canStartAnyway(now)) {
                showChip(R.string.record_gps_weak, R.color.warning);
            } else {
                showChip(R.string.record_gps_searching, R.color.ink_secondary);
            }
            return;
        }
        RunSnapshot s = lastSnapshot;
        if (status == RunSessionStore.Status.PAUSED) {
            showChip(s != null && s.autoPaused
                    ? R.string.record_status_auto_paused : R.string.record_status_paused,
                    R.color.warning);
        } else if (s == null || !s.gpsReady) {
            showChip(s == null || !s.hasLocation
                    ? R.string.record_gps_searching : R.string.record_gps_weak, R.color.warning);
        } else if (s.offRoute) {
            showChip(R.string.record_off_route, R.color.error);
        } else {
            statusChip.setVisibility(View.GONE);   // lari lancar: peta dibiarkan bersih
        }
    }

    private void showChip(@StringRes int text, @ColorRes int color) {
        statusChip.setVisibility(View.VISIBLE);
        statusChip.setText(text);
        int c = ContextCompat.getColor(requireContext(), color);
        statusChip.setTextColor(c);
        TextViewCompat.setCompoundDrawableTintList(statusChip, ColorStateList.valueOf(c));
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
