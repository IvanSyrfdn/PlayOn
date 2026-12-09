package com.example.playon.ui.activities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.playon.R;
import com.example.playon.data.RunRepository;
import com.example.playon.db.RunEntity;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.RunFormat;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.RunText;
import com.example.playon.ui.common.StatView;

import java.util.Objects;

/** Activities: riwayat lari, terbaru di atas. Ketuk untuk membuka Summary-nya. */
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
        Adapter adapter = new Adapter(run -> Navigator.of(this).openSummary(run.id, false));
        list.setAdapter(adapter);

        new RunRepository(requireContext()).history().observe(getViewLifecycleOwner(), runs -> {
            adapter.submitList(runs);
            boolean isEmpty = runs == null || runs.isEmpty();
            empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        });
    }

    interface OnRunClick {
        void onClick(RunEntity run);
    }

    private static final DiffUtil.ItemCallback<RunEntity> DIFF = new DiffUtil.ItemCallback<RunEntity>() {
        @Override
        public boolean areItemsTheSame(@NonNull RunEntity a, @NonNull RunEntity b) {
            return a.id == b.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull RunEntity a, @NonNull RunEntity b) {
            return a.startTs == b.startTs && a.actualDistM == b.actualDistM
                    && a.durationS == b.durationS && Objects.equals(a.routeId, b.routeId);
        }
    };

    private static final class Adapter extends ListAdapter<RunEntity, Holder> {

        private final OnRunClick onClick;

        Adapter(OnRunClick onClick) {
            super(DIFF);
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_activity, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            RunEntity run = getItem(position);
            h.bind(run);
            h.itemView.setOnClickListener(v -> onClick.onClick(run));
        }
    }

    private static final class Holder extends RecyclerView.ViewHolder {

        private final TextView title;
        private final TextView date;
        private final View routeTag;
        private final View distance;
        private final View time;
        private final View pace;

        Holder(View v) {
            super(v);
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
