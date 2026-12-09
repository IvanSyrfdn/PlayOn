package com.example.playon.ui.profile;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.playon.R;
import com.example.playon.data.AppExecutors;
import com.example.playon.data.PhotoStore;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.AvatarView;
import com.example.playon.ui.common.ChartData;
import com.example.playon.ui.common.CurrentUserViewModel;
import com.example.playon.ui.common.StatView;
import com.example.playon.ui.common.WeekStatsViewModel;
import com.example.playon.ui.common.LineChartView;
import com.example.playon.ui.common.RunText;
import com.example.playon.ui.common.StreakCalendarView;
import com.example.playon.ui.common.StreakViewModel;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.PeriodStats;
import com.example.playon.domain.StreakCalculator;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.TimeZone;
import com.example.playon.ui.activities.ActivitiesFragment;
import com.example.playon.domain.RunFormat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Profil: identitas, statistik minggu ini, Activities, grafik bulanan, kalender streak, dan logout. */
public class ProfileFragment extends Fragment {

    private CurrentUserViewModel vm;
    @Nullable private WeekStatsViewModel weekVm;
    @Nullable private StreakViewModel streakVm;
    @Nullable private List<RunEntity> allRuns;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::onPhotoPicked);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(CurrentUserViewModel.class);
        AvatarView avatar = view.findViewById(R.id.profile_avatar);
        TextView name = view.findViewById(R.id.profile_name);
        TextView username = view.findViewById(R.id.profile_username);

        vm.user().observe(getViewLifecycleOwner(), user -> {
            if (user == null) {
                return;
            }
            avatar.setUser(user.name, user.photoUri);
            name.setText(user.name);
            username.setText(getString(R.string.profile_username, user.username));
        });

        view.findViewById(R.id.profile_photo).setOnClickListener(v -> pickPhoto.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));
        view.findViewById(R.id.profile_logout).setOnClickListener(v -> confirmLogout());
        view.findViewById(R.id.profile_activities).setOnClickListener(
                v -> Navigator.of(this).push(new ActivitiesFragment()));

        weekVm = new ViewModelProvider(this).get(WeekStatsViewModel.class);
        weekVm.week().observe(getViewLifecycleOwner(), this::renderWeek);
        TextView count = view.findViewById(R.id.profile_activities_count);
        weekVm.history().observe(getViewLifecycleOwner(), runs -> {
            int n = runs == null ? 0 : runs.size();
            count.setText(n == 0 ? getString(R.string.profile_activities_none)
                    : getResources().getQuantityString(R.plurals.profile_activities_count, n, n));
            allRuns = runs;
            renderTotals();
            renderMonth();
        });

        streakVm = new ViewModelProvider(this).get(StreakViewModel.class);
        streakVm.streak().observe(getViewLifecycleOwner(), this::renderStreak);
        bindLegend(view.findViewById(R.id.profile_legend_run), R.drawable.bg_dot_brand,
                R.string.streak_legend_run);
        bindLegend(view.findViewById(R.id.profile_legend_rest), R.drawable.bg_circle_brand_soft,
                R.string.streak_legend_rest);
        bindLegend(view.findViewById(R.id.profile_legend_repaired), R.drawable.bg_dot_repaired,
                R.string.streak_legend_repaired);
    }

    private static void bindLegend(View item, int dotRes, int labelRes) {
        item.findViewById(R.id.legend_dot).setBackgroundResource(dotRes);
        ((TextView) item.findViewById(R.id.legend_label)).setText(labelRes);
    }

    /** Total sepanjang waktu di kartu kepala profil. */
    private void renderTotals() {
        View root = getView();
        if (root == null) {
            return;
        }
        double meters = 0;
        if (allRuns != null) {
            for (RunEntity r : allRuns) {
                meters += r.actualDistM;
            }
        }
        ((TextView) root.findViewById(R.id.profile_total_runs)).setText(
                String.valueOf(allRuns == null ? 0 : allRuns.size()));
        ((TextView) root.findViewById(R.id.profile_total_km)).setText(ChartData.totalKm(meters));
    }

    /** Grafik jarak per hari bulan berjalan; label setiap 7 hari mulai tanggal 1. */
    private void renderMonth() {
        View root = getView();
        if (root == null) {
            return;
        }
        TimeZone tz = TimeZone.getDefault();
        long now = System.currentTimeMillis();
        long start = PeriodStats.monthStart(now, tz);
        int days = PeriodStats.daysInMonth(now, tz);
        PeriodStats stats = PeriodStats.of(allRuns, start, days, tz);
        int today = PeriodStats.dayIndex(start, now, tz);
        String[] labels = new String[days];
        for (int i = 0; i < days; i += 7) {
            labels[i] = String.valueOf(i + 1);
        }

        YearMonth month = YearMonth.now();
        ((TextView) root.findViewById(R.id.profile_month_label)).setText(
                month.getMonth().getDisplayName(TextStyle.FULL, RunText.ID) + " " + month.getYear());
        ((TextView) root.findViewById(R.id.profile_month_total)).setText(getString(
                R.string.profile_month_summary, ChartData.totalKm(stats.totalDistanceM),
                RunFormat.duration(stats.totalDurationS)));
        LineChartView chart = root.findViewById(R.id.profile_month_chart);
        chart.setBars(true);
        chart.setData(stats.distancePerDayM, labels, today,
                ChartData.highlight(stats.distancePerDayM, today), ChartData.MIN_SCALE_M,
                ChartData::chipKm);
    }

    private void renderStreak(@Nullable StreakCalculator.Result s) {
        View root = getView();
        if (s == null || root == null) {
            return;
        }
        ((TextView) root.findViewById(R.id.profile_total_streak)).setText(String.valueOf(s.count));
        ((TextView) root.findViewById(R.id.profile_streak_summary)).setText(
                getString(R.string.streak_summary, s.count, s.quotaLeft()));
        ((StreakCalendarView) root.findViewById(R.id.profile_calendar))
                .setData(YearMonth.from(s.today), s);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshWeek();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            refreshWeek();
        }
    }

    private void refreshWeek() {
        if (weekVm != null && isResumed() && !isHidden()) {
            weekVm.refresh();
            renderMonth();
        }
        if (streakVm != null && isResumed() && !isHidden()) {
            streakVm.refresh();
        }
    }

    /** Statistik minggu ini: jarak, waktu, elevation gain. */
    private void renderWeek(@Nullable WeekStatsViewModel.Week w) {
        View root = getView();
        if (w == null || root == null) {
            return;
        }
        StatView.bind(root.findViewById(R.id.profile_stat_distance),
                ChartData.totalKm(w.stats.totalDistanceM), getString(R.string.summary_distance));
        StatView.bind(root.findViewById(R.id.profile_stat_time),
                RunFormat.duration(w.stats.totalDurationS), getString(R.string.summary_time));
        StatView.bind(root.findViewById(R.id.profile_stat_elev),
                RunFormat.meters(w.stats.totalElevGainM), getString(R.string.profile_elev));
    }

    private void onPhotoPicked(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }
        android.content.Context app = requireContext().getApplicationContext();
        AppExecutors.work(() -> {
            Bitmap bmp = PhotoStore.loadScaled(app, uri, PhotoStore.MAX_PX);
            AppExecutors.main(() -> {
                if (bmp == null) {
                    Toast.makeText(app, R.string.photo_failed, Toast.LENGTH_SHORT).show();
                } else {
                    // Avatar diperbarui otomatis lewat LiveData user.
                    vm.auth().updatePhoto(bmp, r -> { });
                }
            });
        });
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_logout_title)
                .setMessage(R.string.profile_logout_body)
                .setPositiveButton(R.string.profile_logout, (d, w) -> {
                    vm.auth().logout();
                    Navigator.of(this).onLoggedOut();
                })
                .setNegativeButton(R.string.action_back, null)
                .show();
    }
}
