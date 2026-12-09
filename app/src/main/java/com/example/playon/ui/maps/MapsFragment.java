package com.example.playon.ui.maps;

import android.Manifest;
import android.content.Intent;
import android.hardware.GeomagneticField;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.playon.R;
import com.example.playon.data.RunRepository;
import com.example.playon.data.SessionStore;
import com.example.playon.db.RouteEntity;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.RouteQueryParser;
import com.example.playon.domain.RunFormat;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.Route;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.RouteNameDialog;
import com.example.playon.ui.common.RunText;
import com.example.playon.ui.common.StatView;
import com.google.android.material.button.MaterialButton;
import com.example.playon.ui.common.LocationSettingsPrompt;
import com.example.playon.ui.map.MapController;
import com.example.playon.ui.map.MapStyles;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;


/**
 * Tab Maps: peta penuh, tombol jenis peta, tombol lokasi saya, avatar dengan kompas, search bar
 * (cari riwayat dan buat rute dari "5 km dalam 30 menit"), History, Saved, dan kartu rute terpilih
 * dengan Mulai Lari dan Simpan. Tamu hanya bisa melihat peta.
 */
public class MapsFragment extends Fragment {

    private MapsViewModel vm;
    private MapController map;
    private RouteBrowserViewModel browser;
    private RouteListAdapter panelAdapter;
    private RouteListAdapter resultsAdapter;

    private static final int PANEL_NONE = 0;
    private static final int PANEL_HISTORY = 1;
    private static final int PANEL_SAVED = 2;
    private int panel = PANEL_NONE;

    /** Back menutup hasil pencarian, panel, atau kartu rute sebelum keluar dari tab. */
    private final OnBackPressedCallback backCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            onBack();
        }
    };

    /** True selama tab terlihat dan resumed: peta, GPS, dan kompas aktif. */
    private boolean active;
    /** Kamera sudah pernah dipusatkan ke lokasi pengguna. */
    private boolean centeredOnce;

    private final Observer<Location> locationObserver = this::onLocation;
    /** Lokasi HP mati: dialog "Aktifkan lokasi". Setelah dinyalakan, lokasi diminta ulang. */
    private final LocationSettingsPrompt locationPrompt =
            new LocationSettingsPrompt(this, () -> {
                vm.onLocationPermissionGranted();
                vm.setFollowing(true);
            });
    private final Observer<Float> headingObserver = this::onHeading;

    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (vm.hasLocationPermission()) {
                    vm.onLocationPermissionGranted();
                    vm.setFollowing(true);
                } else if (!shouldShowRequestPermissionRationale(
                        Manifest.permission.ACCESS_FINE_LOCATION)) {
                    showPermissionDeniedDialog();
                } else {
                    Toast.makeText(requireContext(), R.string.map_location_needed,
                            Toast.LENGTH_SHORT).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_maps, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(MapsViewModel.class);
        TextView attribution = view.findViewById(R.id.maps_attribution);
        map = new MapController(requireContext(), view.findViewById(R.id.maps_map), attribution,
                vm.mapType(), savedInstanceState);
        // Menggeser peta dengan jari mematikan mode ikuti.
        map.setOnUserMoveListener(() -> vm.setFollowing(false));
        map.setOnLoadFailedListener(() -> {
            if (isAdded()) {
                Toast.makeText(requireContext(), R.string.map_load_failed, Toast.LENGTH_SHORT).show();
            }
        });

        view.findViewById(R.id.maps_layers).setOnClickListener(v -> {
            int type = vm.toggleMapType();
            map.setType(type);
            Toast.makeText(requireContext(), type == MapStyles.SATELLITE
                    ? R.string.map_type_satellite : R.string.map_type_standard,
                    Toast.LENGTH_SHORT).show();
        });
        view.findViewById(R.id.maps_my_location).setOnClickListener(v -> onMyLocation());

        setupBrowser(view);

        if (!vm.hasLocationPermission()) {
            Toast.makeText(requireContext(), R.string.map_location_needed, Toast.LENGTH_SHORT).show();
        }
    }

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
        map.onDestroy();
        map = null;
        super.onDestroyView();
    }

    /** Peta dan sensor hanya jalan saat tab ini terlihat, supaya hemat baterai. */
    /** Rute titipan Beranda (saran rute): tampilkan, atau buat rute loop dari posisi sekarang. */
    private void consumeRequest() {
        MapsRequest.consume((route, kind, targetDistM) -> {
            panel = PANEL_NONE;
            requireView().findViewById(R.id.maps_panel).setVisibility(View.GONE);
            ((EditText) requireView().findViewById(R.id.maps_search)).setText("");
            if (route != null) {
                browser.showRoute(route, kind, targetDistM);
            } else if (!vm.hasLocationPermission()) {
                requestLocationPermission();
            } else {
                GeoPoint from = map.getUserPosition();
                android.location.Location last = vm.location().getValue();
                if (from == null && last != null) {
                    from = new GeoPoint(last.getLatitude(), last.getLongitude());
                }
                browser.generate(from, targetDistM, 0);
            }
            updateBackCallback();
        });
    }

    private void updateActive() {
        setActive(isResumed() && !isHidden() && getView() != null);
    }

    private void setActive(boolean shouldBeActive) {
        if (shouldBeActive == active) {
            return;
        }
        active = shouldBeActive;
        updateBackCallback();
        if (active) {
            map.onStart();
            map.onResume();
            map.retryIfFailed();
            vm.location().observe(getViewLifecycleOwner(), locationObserver);
            if (vm.hasLocationPermission()) {
                locationPrompt.askOnce();
            }
            consumeRequest();
            if (vm.heading().isAvailable()) {
                vm.heading().observe(getViewLifecycleOwner(), headingObserver);
            } else {
                map.setHeading(null);
            }
        } else {
            vm.location().removeObserver(locationObserver);
            vm.heading().removeObserver(headingObserver);
            map.onPause();
            map.onStop();
        }
    }

    private void onLocation(Location location) {
        if (location == null) {
            return;
        }
        map.setUserLocation(location);
        vm.heading().setDeclination(new GeomagneticField(
                (float) location.getLatitude(), (float) location.getLongitude(),
                (float) location.getAltitude(), System.currentTimeMillis()).getDeclination());

        GeoPoint p = map.getUserPosition();
        if (!centeredOnce) {
            centeredOnce = true;
            map.moveTo(p, MapController.FOLLOW_ZOOM, false);
        } else if (vm.isFollowing()) {
            map.moveTo(p, 0, true);
        }
    }

    private void onHeading(Float degrees) {
        map.setHeading(degrees);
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
            Toast.makeText(requireContext(), R.string.map_waiting_location, Toast.LENGTH_SHORT).show();
            return;
        }
        double zoom = Math.max(map.getZoom(), MapController.FOLLOW_ZOOM - 1);
        map.moveTo(p, zoom, true);
    }

    private void requestLocationPermission() {
        permissionLauncher.launch(new String[]{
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

    // ------------------------------------------------------------------ History, Saved, search

    private boolean loggedIn() {
        return new SessionStore(requireContext()).isLoggedIn();
    }

    private void setupBrowser(View view) {
        browser = new ViewModelProvider(this).get(RouteBrowserViewModel.class);
        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), backCallback);

        panelAdapter = new RouteListAdapter(new RunRepository(requireContext()), this::onItemClicked);
        RecyclerView panelList = view.findViewById(R.id.maps_panel_list);
        panelList.setLayoutManager(new LinearLayoutManager(requireContext()));
        panelList.setAdapter(panelAdapter);
        resultsAdapter = new RouteListAdapter(new RunRepository(requireContext()), this::onItemClicked);
        RecyclerView resultsList = view.findViewById(R.id.maps_results_list);
        resultsList.setLayoutManager(new LinearLayoutManager(requireContext()));
        resultsList.setAdapter(resultsAdapter);

        view.findViewById(R.id.maps_history).setOnClickListener(v -> openPanel(PANEL_HISTORY));
        view.findViewById(R.id.maps_saved).setOnClickListener(v -> openPanel(PANEL_SAVED));
        view.findViewById(R.id.maps_panel_close).setOnClickListener(v -> openPanel(PANEL_NONE));
        view.findViewById(R.id.maps_card_close).setOnClickListener(v -> browser.cancelSelection());
        view.findViewById(R.id.maps_card_start).setOnClickListener(v -> browser.startRun());
        view.findViewById(R.id.maps_card_save).setOnClickListener(v -> onSaveClicked());

        EditText search = view.findViewById(R.id.maps_search);
        View clear = view.findViewById(R.id.maps_search_clear);
        if (!loggedIn()) {
            // Tamu: search bar tetap terlihat (contoh input), tapi mengetuknya meminta login.
            search.setFocusable(false);
            search.setOnClickListener(v -> Navigator.of(this).requireLogin(R.string.guest_prompt_maps));
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                updateResults();
            }
        });
        search.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                openPanel(PANEL_NONE);
            }
            updateResults();
        });
        search.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                submitSearch();
                return true;
            }
            return false;
        });
        clear.setOnClickListener(v -> search.setText(""));
        view.findViewById(R.id.maps_search_go).setOnClickListener(v -> submitSearch());

        browser.history().observe(getViewLifecycleOwner(), runs -> refreshLists());
        browser.saved().observe(getViewLifecycleOwner(), routes -> refreshLists());
        browser.selection().observe(getViewLifecycleOwner(), this::renderSelection);
        browser.loading().observe(getViewLifecycleOwner(), loading ->
                view.findViewById(R.id.maps_loading).setVisibility(
                        Boolean.TRUE.equals(loading) ? View.VISIBLE : View.GONE));
        browser.message().observe(getViewLifecycleOwner(), e -> {
            Integer res = e.consume();
            if (res != null) {
                Toast.makeText(requireContext(), res, Toast.LENGTH_SHORT).show();
            }
        });
        browser.textMessage().observe(getViewLifecycleOwner(), e -> {
            String text = e.consume();
            if (text != null) {
                Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show();
            }
        });
        browser.started().observe(getViewLifecycleOwner(), e -> {
            if (e.consume() != null) {
                Navigator.of(this).selectTab(R.id.tab_record);
            }
        });
    }

    private void onBack() {
        View root = getView();
        if (root == null) {
            return;
        }
        EditText search = root.findViewById(R.id.maps_search);
        if (search.hasFocus()) {
            hideKeyboard(search);
            search.clearFocus();
        } else if (panel != PANEL_NONE) {
            openPanel(PANEL_NONE);
        } else if (browser.selection().getValue() != null) {
            browser.cancelSelection();
        }
        updateBackCallback();
    }

    private void updateBackCallback() {
        View root = getView();
        boolean consume = false;
        if (active && root != null && browser != null) {
            consume = root.findViewById(R.id.maps_search).hasFocus()
                    || panel != PANEL_NONE
                    || browser.selection().getValue() != null;
        }
        backCallback.setEnabled(consume);
    }

    private void openPanel(int mode) {
        if (mode != PANEL_NONE && !loggedIn()) {
            Navigator.of(this).requireLogin(R.string.guest_prompt_maps);
            return;
        }
        View root = requireView();
        panel = mode;
        if (mode != PANEL_NONE) {
            EditText search = root.findViewById(R.id.maps_search);
            hideKeyboard(search);
            search.clearFocus();
            ((TextView) root.findViewById(R.id.maps_panel_title)).setText(
                    mode == PANEL_HISTORY ? R.string.maps_history : R.string.maps_saved_title);
        }
        refreshLists();
        updateCardVisibility();
        updateBackCallback();
    }

    /** Isi panel dan hasil pencarian dari data terbaru. */
    private void refreshLists() {
        View root = getView();
        if (root == null) {
            return;
        }
        root.findViewById(R.id.maps_panel).setVisibility(panel == PANEL_NONE ? View.GONE : View.VISIBLE);
        if (panel != PANEL_NONE) {
            List<RouteListAdapter.Item> items = panel == PANEL_HISTORY ? historyItems(null)
                    : savedItems(null);
            panelAdapter.setItems(items);
            TextView empty = root.findViewById(R.id.maps_panel_empty);
            empty.setText(panel == PANEL_HISTORY ? R.string.maps_history_empty
                    : R.string.maps_saved_empty);
            empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        }
        updateResults();
    }

    private List<RouteListAdapter.Item> historyItems(@Nullable String filter) {
        List<RouteListAdapter.Item> items = new ArrayList<>();
        List<RunEntity> runs = browser.history().getValue();
        if (runs == null) {
            return items;
        }
        for (RunEntity r : runs) {
            String title = RunText.title(requireContext(), r.startTs);
            String date = RunText.shortDate(r.startTs);
            if (filter != null && !matches(filter, title, date)) {
                continue;
            }
            items.add(new RouteListAdapter.Item(r, title,
                    getString(R.string.maps_item_subtitle, RunFormat.km(r.actualDistM), date)));
        }
        return items;
    }

    private List<RouteListAdapter.Item> savedItems(@Nullable String filter) {
        List<RouteListAdapter.Item> items = new ArrayList<>();
        List<RouteEntity> routes = browser.saved().getValue();
        if (routes == null) {
            return items;
        }
        for (RouteEntity e : routes) {
            String name = e.name == null ? getString(R.string.maps_saved_title) : e.name;
            if (filter != null && !matches(filter, name)) {
                continue;
            }
            String used = e.lastUsedTs > 0 ? RunText.shortDate(e.lastUsedTs)
                    : RunText.shortDate(e.createdTs);
            items.add(new RouteListAdapter.Item(e, name,
                    getString(R.string.maps_item_subtitle, RunFormat.km(e.distanceM), used)));
        }
        return items;
    }

    private static boolean matches(String filter, String... fields) {
        String f = filter.toLowerCase(RunText.ID);
        for (String s : fields) {
            if (s != null && s.toLowerCase(RunText.ID).contains(f)) {
                return true;
            }
        }
        return false;
    }

    /** Dropdown di bawah search bar: rute tersimpan dan riwayat yang cocok, atau petunjuk. */
    private void updateResults() {
        View root = getView();
        if (root == null) {
            return;
        }
        EditText search = root.findViewById(R.id.maps_search);
        String text = search.getText().toString().trim();
        View box = root.findViewById(R.id.maps_results);
        if (!search.hasFocus() || text.isEmpty()) {
            box.setVisibility(View.GONE);
            root.findViewById(R.id.maps_chips).setVisibility(View.VISIBLE);
            updateBackCallback();
            return;
        }
        List<RouteListAdapter.Item> items = savedItems(text);
        items.addAll(historyItems(text));
        if (items.size() > 5) {
            items = new ArrayList<>(items.subList(0, 5));
        }
        resultsAdapter.setItems(items);

        TextView hint = root.findViewById(R.id.maps_results_hint);
        RouteQueryParser.Query q = RouteQueryParser.parse(text);
        if (q.hasDistance()) {
            hint.setText(getString(R.string.maps_query_make, describe(q)));
            hint.setVisibility(View.VISIBLE);
        } else if (items.isEmpty()) {
            hint.setText(R.string.maps_query_ai);
            hint.setVisibility(View.VISIBLE);
        } else {
            hint.setVisibility(View.GONE);
        }
        box.setVisibility(View.VISIBLE);
        root.findViewById(R.id.maps_chips).setVisibility(View.GONE);
        updateBackCallback();
    }

    /** "5 km dalam 30 menit" */
    private String describe(RouteQueryParser.Query q) {
        String km = getString(R.string.value_km, RunFormat.km(q.distanceM));
        if (q.timeS <= 0) {
            return km;
        }
        return km + " · " + RunFormat.duration(q.timeS);
    }

    /**
     * Panah atau Enter: buat rute baru dari kalimat. Kalimat tanpa jarak yang jelas diterjemahkan
     * AI (lihat AiCoach); kalau sedang menyaring History/Saved, Enter tidak memanggil AI.
     */
    private void submitSearch() {
        if (!loggedIn()) {
            Navigator.of(this).requireLogin(R.string.guest_prompt_maps);
            return;
        }
        EditText search = requireView().findViewById(R.id.maps_search);
        String text = search.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        if (!RouteQueryParser.parse(text).hasDistance() && resultsAdapter.getItemCount() > 0) {
            return;
        }
        if (!vm.hasLocationPermission()) {
            requestLocationPermission();
            return;
        }
        hideKeyboard(search);
        search.clearFocus();
        browser.search(text, map.getUserPosition());
    }

    private void onItemClicked(RouteListAdapter.Item item) {
        View root = requireView();
        EditText search = root.findViewById(R.id.maps_search);
        hideKeyboard(search);
        search.clearFocus();
        panel = PANEL_NONE;
        root.findViewById(R.id.maps_panel).setVisibility(View.GONE);
        if (item.source instanceof RunEntity) {
            browser.selectRun((RunEntity) item.source, item.title);
        } else if (item.source instanceof RouteEntity) {
            browser.selectSaved((RouteEntity) item.source);
        }
        updateBackCallback();
    }

    private void renderSelection(@Nullable RouteBrowserViewModel.Selection s) {
        View root = getView();
        if (root == null || map == null) {
            return;
        }
        if (s == null) {
            map.setRoute(null);
            updateCardVisibility();
            updateBackCallback();
            return;
        }
        Route route = s.route;
        vm.setFollowing(false);
        map.setRoute(route.points);

        TextView tag = root.findViewById(R.id.maps_card_tag);
        if (route.saved) {
            tag.setText(R.string.maps_tag_saved);
        } else if (s.kind == RouteBrowserViewModel.KIND_NEW) {
            tag.setText(R.string.maps_tag_new);
        } else {
            tag.setText(R.string.maps_tag_history);
        }
        ((TextView) root.findViewById(R.id.maps_card_title)).setText(cardTitle(s));

        double pace = s.targetTimeS > 0
                ? PaceCalculator.targetPaceSecPerKm(
                        s.targetDistM > 0 ? s.targetDistM : route.distanceM, s.targetTimeS)
                : browser.averagePaceSecPerKm();
        long estimate = s.targetTimeS > 0 ? s.targetTimeS
                : Math.round(pace * route.distanceM / 1000.0);
        StatView.bind(root.findViewById(R.id.maps_card_distance),
                getString(R.string.value_km, RunFormat.km(route.distanceM)),
                getString(R.string.maps_stat_distance));
        StatView.bind(root.findViewById(R.id.maps_card_time), RunFormat.duration(estimate),
                getString(R.string.maps_stat_estimate));
        StatView.bind(root.findViewById(R.id.maps_card_pace),
                PaceCalculator.format(pace) + " /km",
                getString(s.targetTimeS > 0 ? R.string.maps_stat_target_pace
                        : R.string.maps_stat_your_pace));

        MaterialButton save = root.findViewById(R.id.maps_card_save);
        save.setText(route.saved ? R.string.maps_saved_state : R.string.maps_save);
        save.setIconResource(route.saved ? R.drawable.ic_bookmark_filled : R.drawable.ic_bookmark);

        updateCardVisibility();
        updateBackCallback();
        // Tunggu kartu terukur supaya rute tidak tertutup kartu.
        View card = root.findViewById(R.id.maps_card);
        card.post(() -> {
            if (map == null || getView() == null) {
                return;
            }
            int edge = getResources().getDimensionPixelSize(R.dimen.space_xxl);
            int top = root.findViewById(R.id.maps_search_bar).getBottom() + edge * 2;
            int bottom = card.getHeight() + edge;
            map.showAll(route.points, edge, top, edge, bottom, true);
        });
    }

    private String cardTitle(RouteBrowserViewModel.Selection s) {
        if (s.route.name != null && !s.route.name.isEmpty()) {
            return s.route.name;
        }
        if (s.fallbackTitle != null) {
            return s.fallbackTitle;
        }
        return getString(R.string.maps_new_title,
                RunFormat.km(s.targetDistM > 0 ? s.targetDistM : s.route.distanceM));
    }

    private void updateCardVisibility() {
        View root = getView();
        if (root == null) {
            return;
        }
        boolean show = panel == PANEL_NONE && browser.selection().getValue() != null;
        root.findViewById(R.id.maps_card).setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void onSaveClicked() {
        RouteBrowserViewModel.Selection s = browser.selection().getValue();
        if (s == null) {
            return;
        }
        if (s.route.saved) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.maps_unsave_title)
                    .setMessage(getString(R.string.maps_unsave_body, cardTitle(s)))
                    .setPositiveButton(R.string.maps_unsave_action, (d, w) -> browser.unsave())
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
            return;
        }
        RouteNameDialog.show(this, cardTitle(s), browser::save);
    }

    private void hideKeyboard(View v) {
        InputMethodManager imm = (InputMethodManager) requireContext()
                .getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        }
    }
}
