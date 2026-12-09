package com.example.playon.ui.home;

import android.location.Location;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;

import com.example.playon.R;
import com.example.playon.data.LocationRepository;
import com.example.playon.data.SuggestionRepository;
import com.example.playon.domain.PeriodStats;
import com.example.playon.domain.RunFormat;
import com.example.playon.domain.StreakCalculator;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.RouteSuggestion;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.AvatarView;
import com.example.playon.ui.common.ChartData;
import com.example.playon.ui.common.CurrentUserViewModel;
import com.example.playon.ui.common.LineChartView;
import com.example.playon.ui.common.RunText;
import com.example.playon.ui.common.StreakText;
import com.example.playon.ui.common.StreakViewModel;
import com.example.playon.ui.common.SuggestionRows;
import com.example.playon.ui.common.WeekStatsViewModel;
import com.example.playon.ui.maps.MapsRequest;
import com.example.playon.ui.maps.RouteBrowserViewModel;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

/**
 * Beranda (plan master bagian 3): total minggu ini, grafik jarak per hari, dan streak dengan
 * pengingat serta tombol "Nyalakan lagi", dan saran rute (Task 15).
 */
public class HomeFragment extends Fragment {

    @Nullable private WeekStatsViewModel weekVm;
    @Nullable private StreakViewModel streakVm;
    @Nullable private SuggestionRepository suggestions;
    @Nullable private LocationRepository locationRepo;
    /** Posisi pertama yang didapat, untuk membuat rute loop saran di sekitar pengguna. */
    @Nullable private GeoPoint position;
    private final Observer<Location> firstFix = new Observer<Location>() {
        @Override
        public void onChanged(Location l) {
            if (l == null || locationRepo == null || !LocationRepository.isFresh(l)) {
                return;   // Lokasi lama yang tersimpan di HP: tunggu posisi baru.
            }
            // Satu posisi cukup; GPS tidak perlu terus menyala di Beranda.
            locationRepo.location().removeObserver(this);
            position = new GeoPoint(l.getLatitude(), l.getLongitude());
            if (suggestions != null) {
                suggestions.refresh(position);
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        CurrentUserViewModel vm = new ViewModelProvider(this).get(CurrentUserViewModel.class);
        boolean loggedIn = vm.auth().isLoggedIn();

        view.findViewById(R.id.home_guest).setVisibility(loggedIn ? View.GONE : View.VISIBLE);
        view.findViewById(R.id.home_content).setVisibility(loggedIn ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.home_sign_in).setOnClickListener(v -> Navigator.of(this).openLogin());
        view.findViewById(R.id.home_guest_map).setOnClickListener(v -> Navigator.of(this).selectTab(R.id.tab_maps));

        AvatarView avatar = view.findViewById(R.id.home_avatar);
        avatar.setGuest();
        avatar.setOnClickListener(v -> Navigator.of(this).selectTab(R.id.tab_profile));
        vm.user().observe(getViewLifecycleOwner(), user -> {
            if (user != null) {
                avatar.setUser(user.name, user.photoUri);
            }
        });

        if (!loggedIn) {
            return;
        }
        view.findViewById(R.id.home_week_card).setClipToOutline(true);
        view.findViewById(R.id.home_start).setOnClickListener(
                v -> Navigator.of(this).selectTab(R.id.tab_record));
        weekVm = new ViewModelProvider(this).get(WeekStatsViewModel.class);
        weekVm.week().observe(getViewLifecycleOwner(), this::render);
        streakVm = new ViewModelProvider(this).get(StreakViewModel.class);
        streakVm.streak().observe(getViewLifecycleOwner(), this::renderStreak);

        suggestions = SuggestionRepository.get(requireContext());
        locationRepo = new LocationRepository(requireContext());
        ViewGroup suggestList = view.findViewById(R.id.home_suggest_list);
        suggestions.suggestions().observe(getViewLifecycleOwner(),
                list -> SuggestionRows.render(suggestList, list, false, this::openSuggestion));
        view.findViewById(R.id.home_suggest_map).setOnClickListener(
                v -> Navigator.of(this).selectTab(R.id.tab_maps));
    }

    /** Lihat rute saran di tab Maps (kartu Mulai Lari dan Simpan ada di sana). */
    private void openSuggestion(RouteSuggestion s) {
        if (s.route != null) {
            int kind = s.kind != RouteSuggestion.Kind.FAVORITE ? RouteBrowserViewModel.KIND_NEW
                    : s.route.saved ? RouteBrowserViewModel.KIND_SAVED
                    : RouteBrowserViewModel.KIND_HISTORY;
            MapsRequest.showRoute(s.route, kind, s.targetDistM);
        } else {
            MapsRequest.generate(s.targetDistM);
        }
        Navigator.of(this).selectTab(R.id.tab_maps);
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            refresh();
        }
    }

    /** Hari atau minggu bisa sudah berganti sejak terakhir dilihat. */
    private void refresh() {
        if (weekVm != null && isResumed() && !isHidden()) {
            weekVm.refresh();
        }
        if (streakVm != null && isResumed() && !isHidden()) {
            streakVm.refresh();
        }
        if (suggestions != null && locationRepo != null && isResumed() && !isHidden()) {
            suggestions.refresh(position);
            if (position == null && locationRepo.hasPermission()) {
                locationRepo.location().removeObserver(firstFix);
                locationRepo.location().observe(getViewLifecycleOwner(), firstFix);
            }
        }
    }

    private void renderStreak(@Nullable StreakCalculator.Result s) {
        View root = getView();
        if (s == null || root == null) {
            return;
        }
        ((TextView) root.findViewById(R.id.home_streak_count)).setText(String.valueOf(s.count));
        root.findViewById(R.id.home_streak_icon).setAlpha(s.alive ? 1f : 0.4f);
        root.findViewById(R.id.home_streak_badge).setContentDescription(
                s.count + " " + getString(R.string.streak_label));
        ((TextView) root.findViewById(R.id.home_streak_hint))
                .setText(StreakText.hint(requireContext(), s));

        View banner = root.findViewById(R.id.home_repair);
        banner.setVisibility(s.repairableDay != null ? View.VISIBLE : View.GONE);
        if (s.repairableDay == null) {
            return;
        }
        ((TextView) root.findViewById(R.id.home_repair_title))
                .setText(getString(R.string.streak_repair_title, s.countIfRepaired));
        TextView body = root.findViewById(R.id.home_repair_body);
        View button = root.findViewById(R.id.home_repair_button);
        if (s.canRepair()) {
            body.setText(getString(R.string.streak_repair_body,
                    StreakText.relativeDay(requireContext(), s.today, s.repairDeadline),
                    s.quotaLeft()));
            button.setVisibility(View.VISIBLE);
            button.setOnClickListener(v -> confirmRepair(s));
        } else {
            body.setText(R.string.streak_repair_empty);
            button.setVisibility(View.GONE);
        }
    }

    private void confirmRepair(StreakCalculator.Result s) {
        String day = StreakText.dayName(s.repairableDay);
        day = day.substring(0, 1).toUpperCase(RunText.ID) + day.substring(1);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.streak_repair_confirm_title)
                .setMessage(getString(R.string.streak_repair_confirm_body, day,
                        s.countIfRepaired, s.quotaLeft() - 1))
                .setPositiveButton(R.string.streak_repair_action, (d, w) -> {
                    if (streakVm != null) {
                        streakVm.repair();
                        Toast.makeText(requireContext(), R.string.streak_repaired,
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void render(@Nullable WeekStatsViewModel.Week w) {
        if (w == null || getView() == null) {
            return;
        }
        View root = requireView();
        PeriodStats s = w.stats;
        ((TextView) root.findViewById(R.id.home_week_distance))
                .setText(ChartData.totalKm(s.totalDistanceM));
        TextView sessions = root.findViewById(R.id.home_week_sessions);
        if (s.runCount == 0) {
            sessions.setText(R.string.home_empty_week);
        } else {
            sessions.setText(getResources().getQuantityString(R.plurals.home_sessions,
                    s.runCount, s.runCount, RunFormat.duration(s.totalDurationS)));
        }
        root.findViewById(R.id.home_start).setVisibility(s.runCount == 0 ? View.VISIBLE : View.GONE);

        ((TextView) root.findViewById(R.id.home_week_range)).setText(weekRange(w.startMs));

        LineChartView chart = root.findViewById(R.id.home_chart);
        double[] values = s.distancePerDayM;
        chart.setData(values, ChartData.weekdayLabels(requireContext()), w.todayIndex,
                ChartData.highlight(values, w.todayIndex), ChartData.MIN_SCALE_M,
                ChartData::chipKm);
    }

    /** "7–13 Des", atau "29 Des – 4 Jan" kalau melewati bulan. */
    private static String weekRange(long startMs) {
        long endMs = PeriodStats.addDays(startMs, WeekStatsViewModel.DAYS - 1, TimeZone.getDefault());
        SimpleDateFormat day = new SimpleDateFormat("d", RunText.ID);
        SimpleDateFormat dayMonth = new SimpleDateFormat("d MMM", RunText.ID);
        SimpleDateFormat month = new SimpleDateFormat("MM", RunText.ID);
        Date a = new Date(startMs);
        Date b = new Date(endMs);
        if (month.format(a).equals(month.format(b))) {
            return day.format(a) + "–" + dayMonth.format(b);
        }
        return dayMonth.format(a) + " – " + dayMonth.format(b);
    }
}
