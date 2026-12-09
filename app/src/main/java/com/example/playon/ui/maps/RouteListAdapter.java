package com.example.playon.ui.maps;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.example.playon.R;
import com.example.playon.data.RouteJson;
import com.example.playon.data.RunRepository;
import com.example.playon.db.RouteEntity;
import com.example.playon.db.RunEntity;
import com.example.playon.db.TrackPointEntity;
import com.example.playon.model.GeoPoint;
import com.example.playon.ui.common.RouteThumbView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Daftar History, Saved, dan hasil pencarian di tab Maps, dengan thumbnail bentuk rute. */
class RouteListAdapter extends RecyclerView.Adapter<RouteListAdapter.Holder> {

    /** Satu baris. {@code source} berisi RunEntity (riwayat) atau RouteEntity (tersimpan). */
    static final class Item {
        final Object source;
        final String title;
        final String subtitle;

        Item(Object source, String title, String subtitle) {
            this.source = source;
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    interface OnItemClick {
        void onClick(Item item);
    }

    /** Jejak untuk thumbnail cukup sekitar 80 titik. */
    private static final int THUMB_POINTS = 80;

    private final List<Item> items = new ArrayList<>();
    private final OnItemClick listener;
    private final RunRepository runs;
    private final Map<String, List<GeoPoint>> thumbs = new HashMap<>();
    private final Set<String> loading = new HashSet<>();

    RouteListAdapter(RunRepository runs, OnItemClick listener) {
        this.runs = runs;
        this.listener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    void setItems(List<Item> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_route, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        Item item = items.get(position);
        h.title.setText(item.title);
        h.subtitle.setText(item.subtitle);
        h.thumb.setPoints(thumbFor(item));
        h.itemView.setOnClickListener(v -> listener.onClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    /** Rute tersimpan: langsung dari pointsJson. Riwayat: TrackPoint dimuat sekali di thread database. */
    @Nullable
    private List<GeoPoint> thumbFor(Item item) {
        if (item.source instanceof RouteEntity) {
            RouteEntity route = (RouteEntity) item.source;
            String key = "route" + route.id;
            List<GeoPoint> cached = thumbs.get(key);
            if (cached == null) {
                cached = sample(RouteJson.fromJson(route.pointsJson));
                thumbs.put(key, cached);
            }
            return cached;
        }
        if (item.source instanceof RunEntity) {
            long runId = ((RunEntity) item.source).id;
            String key = "run" + runId;
            List<GeoPoint> cached = thumbs.get(key);
            if (cached == null && loading.add(key)) {
                runs.getPoints(runId, points -> {
                    loading.remove(key);
                    thumbs.put(key, sampleTrack(points));
                    for (int i = 0; i < items.size(); i++) {
                        if (items.get(i).source instanceof RunEntity
                                && ((RunEntity) items.get(i).source).id == runId) {
                            notifyItemChanged(i);
                        }
                    }
                });
            }
            return cached;
        }
        return null;
    }

    private static List<GeoPoint> sample(@Nullable List<GeoPoint> points) {
        List<GeoPoint> list = new ArrayList<>();
        if (points == null || points.isEmpty()) {
            return list;
        }
        int step = Math.max(1, points.size() / THUMB_POINTS);
        for (int i = 0; i < points.size(); i += step) {
            list.add(points.get(i));
        }
        list.add(points.get(points.size() - 1));
        return list;
    }

    private static List<GeoPoint> sampleTrack(@Nullable List<TrackPointEntity> points) {
        List<GeoPoint> list = new ArrayList<>();
        if (points != null) {
            for (TrackPointEntity p : points) {
                list.add(new GeoPoint(p.lat, p.lon));
            }
        }
        return sample(list);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final RouteThumbView thumb;
        final TextView title;
        final TextView subtitle;

        Holder(View v) {
            super(v);
            thumb = v.findViewById(R.id.route_item_thumb);
            title = v.findViewById(R.id.route_item_title);
            subtitle = v.findViewById(R.id.route_item_subtitle);
        }
    }
}
