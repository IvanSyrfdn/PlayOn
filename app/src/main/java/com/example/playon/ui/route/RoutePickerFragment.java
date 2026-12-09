package com.example.playon.ui.route;

import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.playon.R;
import com.example.playon.domain.NumberInput;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.RunValidator;
import com.example.playon.data.RouteRepository;
import com.example.playon.db.RouteEntity;
import com.example.playon.domain.RunFormat;
import com.example.playon.domain.AiQuery;
import com.example.playon.model.RouteSuggestion;
import com.example.playon.model.RunPlan;
import com.example.playon.ui.common.SuggestionRows;
import com.example.playon.service.RunSessionStore;
import com.example.playon.ui.common.RunText;
import com.example.playon.model.ValidationResult;
import com.example.playon.ui.Navigator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.Locale;

/**
 * Pilih Rute (plan master bagian 3 dan 10). Target jarak wajib, waktu opsional. Setelah ORS
 * membuat rute, rencana disimpan di RunSessionStore dan layar ditutup: Record langsung
 * menampilkan rutenya.
 */
public class RoutePickerFragment extends Fragment {

    private static final double DEFAULT_DIST_KM = 5;

    private RoutePickerViewModel vm;
    private TextInputLayout distanceLayout;
    private TextInputLayout timeLayout;
    private EditText distanceInput;
    private EditText timeInput;
    private TextView paceText;
    private TextView warningText;
    private TextView errorText;
    private MaterialButton generateButton;
    private EditText searchInput;
    private MaterialButton searchButton;
    private int savedCount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_route_picker, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(RoutePickerViewModel.class);
        distanceLayout = view.findViewById(R.id.picker_distance_layout);
        timeLayout = view.findViewById(R.id.picker_time_layout);
        distanceInput = view.findViewById(R.id.picker_distance);
        timeInput = view.findViewById(R.id.picker_time);
        paceText = view.findViewById(R.id.picker_pace);
        warningText = view.findViewById(R.id.picker_warning);
        errorText = view.findViewById(R.id.picker_error);
        generateButton = view.findViewById(R.id.picker_generate);
        searchInput = view.findViewById(R.id.picker_search);
        searchButton = view.findViewById(R.id.picker_search_go);

        view.findViewById(R.id.picker_back).setOnClickListener(v -> Navigator.of(this).back());

        if (savedInstanceState == null) {
            prefill();
        }
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Error hilang begitu input diubah.
                distanceLayout.setError(null);
                timeLayout.setError(null);
                errorText.setVisibility(View.GONE);
                renderPace();
            }
        };
        distanceInput.addTextChangedListener(watcher);
        timeInput.addTextChangedListener(watcher);
        timeInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        generateButton.setOnClickListener(v -> submit());
        renderPace();

        vm.location().observe(getViewLifecycleOwner(), vm::onLocation);
        vm.loading().observe(getViewLifecycleOwner(), loading -> renderBusy());
        vm.searching().observe(getViewLifecycleOwner(), searching -> renderBusy());
        searchButton.setOnClickListener(v -> search());
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search();
                return true;
            }
            return false;
        });
        vm.searchResult().observe(getViewLifecycleOwner(), e -> {
            AiQuery q = e == null ? null : e.consume();
            if (q != null) {
                fillForm(q.distanceM, q.timeS);
                submit();
            }
        });
        ViewGroup suggestList = view.findViewById(R.id.picker_suggest_list);
        com.google.android.material.button.MaterialButtonToggleGroup tabs =
                view.findViewById(R.id.picker_tabs);
        tabs.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) {
                renderTab(view, id == R.id.picker_tab_saved);
            }
        });
        renderTab(view, tabs.getCheckedButtonId() == R.id.picker_tab_saved);
        vm.suggestions().observe(getViewLifecycleOwner(),
                list -> SuggestionRows.render(suggestList, list, true, this::useSuggestion));
        vm.error().observe(getViewLifecycleOwner(), e -> {
            Integer res = e == null ? null : e.consume();
            if (res != null) {
                errorText.setText(res);
                errorText.setVisibility(View.VISIBLE);
            }
        });
        new RouteRepository(requireContext()).savedRoutes()
                .observe(getViewLifecycleOwner(), this::renderSaved);
        vm.done().observe(getViewLifecycleOwner(), e -> {
            if (e != null && e.consume() != null) {
                Navigator.of(this).back();
            }
        });
    }

    /** Form, search bar, dan tombol nonaktif selama rute dibuat atau kalimat diterjemahkan. */
    private void renderBusy() {
        boolean generating = Boolean.TRUE.equals(vm.loading().getValue());
        boolean searching = Boolean.TRUE.equals(vm.searching().getValue());
        boolean busy = generating || searching;
        generateButton.setEnabled(!busy);
        generateButton.setText(searching ? R.string.picker_searching
                : generating ? R.string.picker_generating : R.string.picker_generate);
        distanceInput.setEnabled(!busy);
        timeInput.setEnabled(!busy);
        searchInput.setEnabled(!busy);
        searchButton.setEnabled(!busy);
    }

    private void search() {
        errorText.setVisibility(View.GONE);
        hideKeyboard();
        vm.search(searchInput.getText().toString());
    }

    private void fillForm(double distM, int timeS) {
        distanceInput.setText(formatKm(distM / 1000.0));
        timeInput.setText(timeS > 0 ? String.valueOf(Math.round(timeS / 60.0)) : "");
    }

    /**
     * Saran rute: rute yang sudah ada langsung dipakai (target waktu dari form kalau masuk
     * akal); saran yang rutenya belum dibuat mengisi form dan membuat rute loop.
     */
    private void useSuggestion(RouteSuggestion s) {
        if (s.route == null) {
            fillForm(s.targetDistM, 0);
            submit();
            return;
        }
        int timeS = timeS();
        if (timeS < 0 || !RunValidator.validate(s.distanceM(), timeS).valid) {
            timeS = 0;
        }
        RunSessionStore.get().setPlan(RunPlan.forRoute(s.route, s.targetDistM, timeS));
        Navigator.of(this).back();
    }

    /** Isi form dengan target rencana yang sedang dipilih, atau 5 km tanpa target waktu. */
    private void prefill() {
        RunPlan plan = vm.currentPlan();
        double km = plan != null && plan.targetDistM > 0 ? plan.targetDistM / 1000.0 : DEFAULT_DIST_KM;
        distanceInput.setText(formatKm(km));
        if (plan != null && plan.targetTimeS > 0) {
            timeInput.setText(String.valueOf(Math.round(plan.targetTimeS / 60.0)));
        }
    }

    private static String formatKm(double km) {
        if (Math.abs(km - Math.round(km)) < 1e-6) {
            return String.valueOf(Math.round(km));
        }
        return String.format(Locale.US, "%.1f", km).replace('.', ',');
    }

    private double distM() {
        double km = NumberInput.parseDecimal(distanceInput.getText().toString(), Double.NaN);
        return Double.isNaN(km) ? Double.NaN : km * 1000.0;
    }

    /** Menit target, 0 kalau kosong, -1 kalau tidak bisa dibaca. */
    private int timeS() {
        double min = NumberInput.parseDecimal(timeInput.getText().toString(), 0);
        return Double.isNaN(min) ? -1 : (int) Math.round(min * 60);
    }

    /** Target pace dihitung langsung saat mengetik; peringatan elite tampil tanpa menolak. */
    private void renderPace() {
        double distM = distM();
        int timeS = timeS();
        warningText.setVisibility(View.GONE);
        warningText.setTextColor(ContextCompat.getColor(requireContext(), R.color.warning));
        if (Double.isNaN(distM) || distM <= 0 || timeS <= 0) {
            paceText.setText(R.string.picker_pace_none);
            paceText.setTextColor(ContextCompat.getColor(requireContext(), R.color.ink_tertiary));
            return;
        }
        double pace = PaceCalculator.targetPaceSecPerKm(distM, timeS);
        paceText.setText(getString(R.string.picker_pace_value, PaceCalculator.format(pace)));
        paceText.setTextColor(ContextCompat.getColor(requireContext(), R.color.ink));
        ValidationResult r = RunValidator.validate(distM, timeS);
        if (r.valid && r.warning != null) {
            warningText.setText(r.warning);
            warningText.setVisibility(View.VISIBLE);
        }
    }

    private void submit() {
        errorText.setVisibility(View.GONE);
        double distM = distM();
        int timeS = timeS();
        if (Double.isNaN(distM)) {
            distanceLayout.setError(getString(R.string.picker_distance_required));
            distanceInput.requestFocus();
            return;
        }
        if (timeS < 0) {
            timeLayout.setError(getString(R.string.picker_time_invalid));
            timeInput.requestFocus();
            return;
        }
        ValidationResult r = RunValidator.validate(distM, timeS);
        if (!r.valid) {
            // Jarak di luar batas: tandai field jarak. Selain itu masalahnya ada di pace (waktu).
            boolean distanceProblem = distM < RunValidator.MIN_DIST_M
                    || distM > RunValidator.MAX_DIST_M;
            if (distanceProblem) {
                distanceLayout.setError(r.message);
                distanceInput.requestFocus();
            } else {
                // Pesan pace panjang: tampil lebar penuh di bawah baris Target pace.
                timeLayout.setError(getString(R.string.picker_time_check));
                warningText.setTextColor(ContextCompat.getColor(requireContext(), R.color.error));
                warningText.setText(r.message);
                warningText.setVisibility(View.VISIBLE);
                timeInput.requestFocus();
            }
            return;
        }
        hideKeyboard();
        vm.generate(distM, timeS);
    }

    private void hideKeyboard() {
        View focus = requireView().findFocus();
        InputMethodManager imm = (InputMethodManager) requireContext()
                .getSystemService(Context.INPUT_METHOD_SERVICE);
        if (focus != null && imm != null) {
            imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
            focus.clearFocus();
        }
    }

    /** Rute tersimpan: ketuk untuk langsung memakainya, target waktu dari form kalau masuk akal. */
    private void renderSaved(@Nullable List<RouteEntity> routes) {
        View root = getView();
        if (root == null) {
            return;
        }
        ViewGroup list = root.findViewById(R.id.picker_saved_list);
        list.removeAllViews();
        int count = routes == null ? 0 : routes.size();
        ((TextView) root.findViewById(R.id.picker_tab_saved)).setText(count == 0
                ? getString(R.string.picker_tab_saved)
                : getString(R.string.picker_tab_saved_count, count));
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < count; i++) {
            RouteEntity e = routes.get(i);
            View row = inflater.inflate(R.layout.item_route_pick, list, false);
            ((TextView) row.findViewById(R.id.route_pick_title)).setText(
                    e.name == null ? getString(R.string.maps_saved_title) : e.name);
            long ts = e.lastUsedTs > 0 ? e.lastUsedTs : e.createdTs;
            ((TextView) row.findViewById(R.id.route_pick_subtitle)).setText(getString(
                    R.string.maps_item_subtitle, RunFormat.km(e.distanceM), RunText.shortDate(ts)));
            row.findViewById(R.id.route_pick_use).setOnClickListener(v -> useSaved(e));
            if (i == 0) {
                ((ViewGroup.MarginLayoutParams) row.getLayoutParams()).topMargin = 0;
            }
            list.addView(row);
        }
        savedCount = count;
        com.google.android.material.button.MaterialButtonToggleGroup tabs =
                root.findViewById(R.id.picker_tabs);
        renderTab(root, tabs.getCheckedButtonId() == R.id.picker_tab_saved);
    }

    /** Ref2: tab Saran rute atau Rute tersimpan, satu daftar tampil sekaligus. */
    private void renderTab(View root, boolean saved) {
        root.findViewById(R.id.picker_suggest_list).setVisibility(saved ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.picker_saved_list).setVisibility(
                saved && savedCount > 0 ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.picker_saved_empty).setVisibility(
                saved && savedCount == 0 ? View.VISIBLE : View.GONE);
    }

    private void useSaved(RouteEntity e) {
        int timeS = timeS();
        if (timeS < 0 || !RunValidator.validate(e.distanceM, timeS).valid) {
            timeS = 0;
        }
        RunSessionStore.get().setPlan(RunPlan.forRoute(RouteRepository.toRoute(e), e.distanceM, timeS));
        Navigator.of(this).back();
    }
}
