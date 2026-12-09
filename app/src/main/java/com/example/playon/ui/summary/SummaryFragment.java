package com.example.playon.ui.summary;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.playon.R;
import com.example.playon.data.AppPrefs;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.RunFormat;
import com.example.playon.domain.RunLength;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.Split;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.RouteNameDialog;
import com.example.playon.ui.common.RunText;
import com.example.playon.ui.common.StatView;
import com.example.playon.ui.map.MapController;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

/**
 * Summary satu lari (plan master bagian 3). Dibuka setelah lari selesai (dengan tombol Selesai
 * yang menutup Record) atau dari Activities.
 */
public class SummaryFragment extends Fragment {

    private static final String ARG_RUN_ID = "run_id";
    private static final String ARG_FROM_RECORD = "from_record";

    private SummaryViewModel vm;
    private MapController map;
    private boolean fromRecord;

    /** Setelah lari: back dan tombol Selesai sama-sama menutup Summary dan layar Record. */
    private final OnBackPressedCallback closeRecordCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            closeAfterRun();
        }
    };

    public static SummaryFragment newInstance(long runId, boolean fromRecord) {
        SummaryFragment f = new SummaryFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_RUN_ID, runId);
        b.putBoolean(ARG_FROM_RECORD, fromRecord);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_summary, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        long runId = requireArguments().getLong(ARG_RUN_ID);
        fromRecord = requireArguments().getBoolean(ARG_FROM_RECORD);
        vm = new ViewModelProvider(this).get(SummaryViewModel.class);

        map = new MapController(requireContext(), view.findViewById(R.id.summary_map),
                view.findViewById(R.id.summary_attribution),
                new AppPrefs(requireContext()).getMapType(), savedInstanceState);
        map.setGesturesEnabled(false);
        view.findViewById(R.id.summary_map_card).setClipToOutline(true);

        view.findViewById(R.id.summary_back).setOnClickListener(v -> {
            if (fromRecord) {
                closeAfterRun();
            } else {
                Navigator.of(this).back();
            }
        });
        view.findViewById(R.id.summary_delete).setOnClickListener(v -> confirmDelete());
        view.findViewById(R.id.summary_save).setOnClickListener(v -> onSaveClicked());
        view.findViewById(R.id.summary_done_bar).setVisibility(fromRecord ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.summary_done).setOnClickListener(v -> closeAfterRun());
        closeRecordCallback.setEnabled(fromRecord);
        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), closeRecordCallback);

        vm.data().observe(getViewLifecycleOwner(), this::render);
        vm.evaluation().observe(getViewLifecycleOwner(), this::renderEvaluation);
        vm.savedChanged().observe(getViewLifecycleOwner(), e -> {
            Boolean saved = e == null ? null : e.consume();
            if (saved != null) {
                Toast.makeText(requireContext(), saved ? R.string.maps_saved : R.string.maps_unsaved,
                        Toast.LENGTH_SHORT).show();
            }
        });
        vm.deleted().observe(getViewLifecycleOwner(), e -> {
            if (e != null && e.consume() != null) {
                Toast.makeText(requireContext(), R.string.summary_deleted, Toast.LENGTH_SHORT).show();
                leave();
            }
        });
        vm.load(runId);
    }

    // ------------------------------------------------------------------ siklus hidup peta

    @Override
    public void onStart() {
        super.onStart();
        map.onStart();
    }

    @Override
    public void onResume() {
        super.onResume();
        map.onResume();
    }

    @Override
    public void onPause() {
        map.onPause();
        super.onPause();
    }

    @Override
    public void onStop() {
        map.onStop();
        super.onStop();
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
        map.onDestroy();
        map = null;
        super.onDestroyView();
    }

    // ------------------------------------------------------------------ tampilan

    private void render(@Nullable SummaryViewModel.Data d) {
        if (d == null) {
            return;
        }
        View root = requireView();
        RunEntity run = d.run;
        if (run == null) {
            Toast.makeText(requireContext(), R.string.summary_not_found, Toast.LENGTH_SHORT).show();
            leave();
            return;
        }

        renderSave(d);

        ((TextView) root.findViewById(R.id.summary_name))
                .setText(RunText.title(requireContext(), run.startTs));
        ((TextView) root.findViewById(R.id.summary_date)).setText(RunText.longDate(run.startTs));

        // Peta: rute (kalau ada) dan jejak, kamera memuat semuanya.
        map.setRoute(d.route.isEmpty() ? null : d.route);
        map.setTrack(d.track);
        root.findViewById(R.id.summary_route_tag)
                .setVisibility(d.route.isEmpty() ? View.GONE : View.VISIBLE);
        List<GeoPoint> all = new ArrayList<>(d.track);
        all.addAll(d.route);
        if (!all.isEmpty()) {
            // Tunggu ukuran peta final, supaya seluruh jejak muat di kartu.
            View mapView = root.findViewById(R.id.summary_map);
            int padding = getResources().getDimensionPixelSize(R.dimen.space_xxl);
            mapView.post(() -> {
                if (map != null) {
                    map.showAll(all, padding, false);
                }
            });
        }

        View dist = root.findViewById(R.id.summary_stat_distance);
        StatView.bind(dist, RunFormat.km(run.actualDistM), getString(R.string.summary_distance));
        StatView.setValueColor(dist, ContextCompat.getColor(requireContext(), R.color.brand));
        StatView.bind(root.findViewById(R.id.summary_stat_time),
                RunFormat.duration(run.durationS), getString(R.string.summary_time));
        StatView.bind(root.findViewById(R.id.summary_stat_pace),
                PaceCalculator.format(PaceCalculator.targetPaceSecPerKm(run.actualDistM,
                        run.durationS)), getString(R.string.summary_pace));

        float small = getResources().getDimension(R.dimen.text_body_lg);
        View steps = root.findViewById(R.id.summary_stat_steps);
        steps.setVisibility(run.steps >= 0 ? View.VISIBLE : View.GONE);
        StatView.bind(steps, RunText.count(run.steps), getString(R.string.summary_steps));
        StatView.setValueSize(steps, small);

        View elev = root.findViewById(R.id.summary_stat_elev);
        StatView.bind(elev, getString(R.string.summary_elev_value, RunFormat.meters(run.elevGainM)),
                getString(R.string.summary_elev));
        StatView.setValueSize(elev, small);

        View target = root.findViewById(R.id.summary_stat_target);
        boolean hasTarget = run.targetTimeS > 0 && run.targetDistM > 0;
        target.setVisibility(hasTarget ? View.VISIBLE : View.GONE);
        if (hasTarget) {
            StatView.bind(target, PaceCalculator.format(
                    PaceCalculator.targetPaceSecPerKm(run.targetDistM, run.targetTimeS)),
                    getString(R.string.summary_target_pace));
            StatView.setValueSize(target, small);
        }

        root.findViewById(R.id.summary_streak_note).setVisibility(
                RunLength.countsForStreak(run.actualDistM, run.durationS) ? View.GONE : View.VISIBLE);

        renderSplits(root, d.splits);
    }

    /** Batang lebih panjang = lebih cepat. Km tercepat diberi warna brand. */
    /** Null berarti evaluasi masih disusun. */
    private void renderEvaluation(@Nullable String text) {
        TextView view = requireView().findViewById(R.id.summary_eval_text);
        boolean ready = text != null && !text.isEmpty();
        view.setText(ready ? text : getString(R.string.summary_eval_loading));
        view.setTextColor(ContextCompat.getColor(requireContext(),
                ready ? R.color.ink : R.color.ink_tertiary));
    }

    private void renderSplits(View root, List<Split> splits) {
        LinearLayout list = root.findViewById(R.id.summary_splits);
        list.removeAllViews();
        root.findViewById(R.id.summary_splits_empty)
                .setVisibility(splits.isEmpty() ? View.VISIBLE : View.GONE);
        if (splits.isEmpty()) {
            return;
        }
        double fastest = Double.MAX_VALUE;
        double slowest = 0;
        for (Split s : splits) {
            fastest = Math.min(fastest, s.paceSecPerKm);
            slowest = Math.max(slowest, s.paceSecPerKm);
        }
        int brand = ContextCompat.getColor(requireContext(), R.color.brand);
        int ink = ContextCompat.getColor(requireContext(), R.color.ink);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Split s : splits) {
            View row = inflater.inflate(R.layout.item_split, list, false);
            boolean best = splits.size() > 1 && s.paceSecPerKm == fastest && slowest > fastest;
            TextView km = row.findViewById(R.id.split_km);
            TextView pace = row.findViewById(R.id.split_pace);
            km.setText(getString(R.string.summary_split_km, s.km));
            pace.setText(getString(R.string.picker_pace_value, PaceCalculator.format(s.paceSecPerKm)));
            LinearProgressIndicator bar = row.findViewById(R.id.split_bar);
            // Km paling lambat tetap 40% supaya selisih kecil masih terlihat.
            double ratio = slowest > fastest
                    ? 1.0 - 0.6 * (s.paceSecPerKm - fastest) / (slowest - fastest) : 1.0;
            bar.setProgressCompat((int) Math.round(ratio * bar.getMax()), false);
            if (best) {
                bar.setIndicatorColor(brand);
                km.setTextColor(brand);
                pace.setTextColor(brand);
            } else {
                pace.setTextColor(ink);
            }
            list.addView(row);
        }
    }

    // ------------------------------------------------------------------ aksi

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.summary_delete_title)
                .setMessage(R.string.summary_delete_body)
                .setPositiveButton(R.string.summary_delete, (d, w) -> vm.delete())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void leave() {
        if (fromRecord) {
            closeAfterRun();
        } else {
            Navigator.of(this).back();
        }
    }

    private void closeAfterRun() {
        closeRecordCallback.setEnabled(false);
        Navigator nav = Navigator.of(this);
        nav.back();
        nav.closeRecord();
    }

    /** Ikon simpan rute di top bar: terisi kalau rute lari ini sudah ada di Saved. */
    private void renderSave(SummaryViewModel.Data d) {
        MaterialButton save = requireView().findViewById(R.id.summary_save);
        save.setVisibility(d.savable == null ? View.GONE : View.VISIBLE);
        if (d.savable == null) {
            return;
        }
        boolean saved = d.savable.saved;
        save.setIconResource(saved ? R.drawable.ic_bookmark_filled : R.drawable.ic_bookmark);
        save.setText(saved ? R.string.summary_route_saved : R.string.summary_save_route);
        // Ketuk lagi untuk menghapus dari Saved, jadi labelnya tetap menjelaskan aksi itu.
        CharSequence label = getString(saved ? R.string.summary_unsave_route
                : R.string.summary_save_route);
        save.setContentDescription(label);
        save.setTooltipText(label);
    }

    private void onSaveClicked() {
        SummaryViewModel.Data d = vm.data().getValue();
        if (d == null || d.savable == null || d.run == null) {
            return;
        }
        if (d.savable.saved) {
            String name = d.savable.name == null ? "" : d.savable.name;
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.maps_unsave_title)
                    .setMessage(getString(R.string.maps_unsave_body, name))
                    .setPositiveButton(R.string.maps_unsave_action, (dlg, w) -> vm.unsave())
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
            return;
        }
        String suggestion = d.savable.name != null ? d.savable.name
                : RunText.title(requireContext(), d.run.startTs);
        RouteNameDialog.show(this, suggestion, vm::save);
    }
}
