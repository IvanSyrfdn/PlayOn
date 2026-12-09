package com.example.playon.ui.maps;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.playon.R;

import java.util.ArrayList;
import java.util.List;

/** Daftar History, Saved, dan hasil pencarian di tab Maps. */
class RouteListAdapter extends RecyclerView.Adapter<RouteListAdapter.Holder> {

    /** Satu baris. {@code source} berisi RunEntity (riwayat) atau RouteEntity (tersimpan). */
    static final class Item {
        final Object source;
        final String title;
        final String subtitle;
        @DrawableRes final int icon;

        Item(Object source, String title, String subtitle, @DrawableRes int icon) {
            this.source = source;
            this.title = title;
            this.subtitle = subtitle;
            this.icon = icon;
        }
    }

    interface OnItemClick {
        void onClick(Item item);
    }

    private final List<Item> items = new ArrayList<>();
    private final OnItemClick listener;

    RouteListAdapter(OnItemClick listener) {
        this.listener = listener;
    }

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
        h.icon.setImageResource(item.icon);
        h.itemView.setOnClickListener(v -> listener.onClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView subtitle;

        Holder(View v) {
            super(v);
            icon = v.findViewById(R.id.route_item_icon);
            title = v.findViewById(R.id.route_item_title);
            subtitle = v.findViewById(R.id.route_item_subtitle);
        }
    }
}
