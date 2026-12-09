package com.example.playon.ui.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import android.annotation.SuppressLint;
import android.util.LongSparseArray;

import androidx.recyclerview.widget.RecyclerView;

import com.example.playon.R;
import com.example.playon.data.RunRepository;
import com.example.playon.db.RunEntity;
import com.example.playon.db.TrackPointEntity;
import com.example.playon.model.GeoPoint;
import com.example.playon.ui.common.ChartData;
import com.example.playon.ui.common.RouteThumbView;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.RunFormat;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.RunText;
import com.example.playon.ui.common.StatView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Activities: riwayat lari per bulan, terbaru di atas, dengan bentuk jejaknya. Ketuk untuk membuka Summary-nya. */
public class ActivitiesFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_activities, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        view.findViewById(R.id.activities_back).setOnClickListener(v -> Navigator.of(this).back());
        view.findViewById(R.id.activities_start).setOnClickListener(v -> {
            Navigator nav = Navigator.of(this);
            nav.back();
            nav.selectTab(R.id.tab_record);
        });

        RecyclerView list = view.findViewById(R.id.activities_list);
        View empty = view.findViewById(R.id.activities_empty);
        RunRepository repo = new RunRepository(requireContext());
        Adapter adapter = new Adapter(repo, run -> Navigator.of(this).openSummary(run.id, false));
        list.setAdapter(adapter);

        repo.history().observe(getViewLifecycleOwner(), runs -> {
            adapter.setRuns(runs);
            boolean isEmpty = runs == null || runs.isEmpty();
            empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        });
    }

    interface OnRunClick {
        void onClick(RunEntity run);
    }

    /** Kepala kelompok satu bulan. */
    private static final class MonthHeader {
        final String label;
        int count;
        double meters;

        MonthHeader(String label) {
            this.label = label;
        }
    }

    /** Daftar campuran: kepala bulan lalu lari-lari di bulan itu (terbaru di atas). */
    private static final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

        private static final int TYPE_HEADER = 0;
        private static final int TYPE_RUN = 1;
        /** Jejak untuk thumbnail cukup sekitar 80 titik. */
        private static final int THUMB_POINTS = 80;

        private final RunRepository repo;
        private final OnRunClick onClick;
        private final List<Object> rows = new ArrayList<>();
        private final LongSparseArray<List<GeoPoint>> thumbs = new LongSparseArray<>();
        private final Set<Long> loading = new HashSet<>();

        Adapter(RunRepository repo, OnRunClick onClick) {
            this.repo = repo;
            this.onClick = onClick;
        }

        @SuppressLint("NotifyDataSetChanged")
        void setRuns(@Nullable List<RunEntity> runs) {
            rows.clear();
            if (runs != null) {
                SimpleDateFormat month = new SimpleDateFormat("MMMM yyyy", RunText.ID);
                MonthHeader current = null;
                for (RunEntity run : runs) {
                    String label = month.format(new Date(run.startTs)).toUpperCase(RunText.ID);
                    if (current == null || !current.label.equals(label)) {
                        current = new MonthHeader(label);
                        rows.add(current);
                    }
                    current.count++;
                    current.meters += run.actualDistM;
                    rows.add(run);
                }
            }
            notifyDataSetChanged();
        }

        @Override
        public int getItemCount() {
            return rows.size();
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position) instanceof MonthHeader ? TYPE_HEADER : TYPE_RUN;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == TYPE_HEADER) {
                return new HeaderHolder(inflater.inflate(R.layout.item_activity_header, parent, false));
            }
            return new Holder(inflater.inflate(R.layout.item_activity, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            Object row = rows.get(position);
            if (holder instanceof HeaderHolder) {
                ((HeaderHolder) holder).bind((MonthHeader) row);
                return;
            }
            RunEntity run = (RunEntity) row;
            Holder h = (Holder) holder;
            h.bind(run);
            h.itemView.setOnClickListener(v -> onClick.onClick(run));
            h.thumb.setPoints(thumbs.get(run.id));
            if (thumbs.get(run.id) == null && loading.add(run.id)) {
                repo.getPoints(run.id, points -> {
                    loading.remove(run.id);
                    thumbs.put(run.id, sample(points));
                    int index = rows.indexOf(run);
                    if (index >= 0) {
                        notifyItemChanged(index);
                    }
                });
            }
        }

        private static List<GeoPoint> sample(@Nullable List<TrackPointEntity> points) {
            List<GeoPoint> list = new ArrayList<>();
            if (points == null || points.isEmpty()) {
                return list;
            }
            int step = Math.max(1, points.size() / THUMB_POINTS);
            for (int i = 0; i < points.size(); i += step) {
                TrackPointEntity p = points.get(i);
                list.add(new GeoPoint(p.lat, p.lon));
            }
            TrackPointEntity last = points.get(points.size() - 1);
            list.add(new GeoPoint(last.lat, last.lon));
            return list;
        }
    }

    private static final class HeaderHolder extends RecyclerView.ViewHolder {

        private final TextView month;
        private final TextView summary;

        HeaderHolder(View v) {
            super(v);
            month = v.findViewById(R.id.activity_header_month);
            summary = v.findViewById(R.id.activity_header_summary);
        }

        void bind(MonthHeader header) {
            month.setText(header.label);
            summary.setText(itemView.getContext().getResources().getQuantityString(
                    R.plurals.activities_month_summary, header.count, header.count,
                    ChartData.totalKm(header.meters)));
        }
    }

    private static final class Holder extends RecyclerView.ViewHolder {

        final RouteThumbView thumb;
        private final TextView title;
        private final TextView date;
        private final View routeTag;
        private final View distance;
        private final View time;
        private final View pace;

        Holder(View v) {
            super(v);
            thumb = v.findViewById(R.id.activity_thumb);
            title = v.findViewById(R.id.activity_title);
            date = v.findViewById(R.id.activity_date);
            routeTag = v.findViewById(R.id.activity_route_tag);
            distance = v.findViewById(R.id.activity_distance);
            time = v.findViewById(R.id.activity_time);
            pace = v.findViewById(R.id.activity_pace);
        }

        void bind(RunEntity run) {
            android.content.Context c = itemView.getContext();
            title.setText(RunText.title(c, run.startTs));
            date.setText(RunText.shortDate(run.startTs));
            routeTag.setVisibility(run.routeId != null ? View.VISIBLE : View.GONE);
            StatView.bind(distance, c.getString(R.string.value_km, RunFormat.km(run.actualDistM)),
                    c.getString(R.string.summary_distance_short));
            StatView.bind(time, RunFormat.duration(run.durationS), c.getString(R.string.summary_time));
            StatView.bind(pace, c.getString(R.string.picker_pace_value, PaceCalculator.format(
                    PaceCalculator.targetPaceSecPerKm(run.actualDistM, run.durationS))),
                    c.getString(R.string.summary_pace_short));
            itemView.setContentDescription(c.getString(R.string.activities_item_description,
                    title.getText(), date.getText(), RunFormat.km(run.actualDistM),
                    RunFormat.duration(run.durationS)));
        }
    }
}
