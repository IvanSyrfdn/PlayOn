package com.example.playon.ui.consent;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.playon.R;
import com.example.playon.data.AppPrefs;
import com.example.playon.sensor.SensorAvailability;
import com.example.playon.ui.Navigator;

import java.util.ArrayList;
import java.util.List;

/**
 * Meminta izin satu per satu setelah layar Persetujuan, masing-masing dengan penjelasan singkat.
 * Izin yang ditolak tidak menghalangi; fitur terkait meminta lagi saat dipakai.
 */
public class PermissionFragment extends Fragment {

    private static final String KEY_STEPS = "steps";
    private static final String KEY_INDEX = "index";

    private static final int STEP_LOCATION = 0;
    private static final int STEP_NOTIFICATION = 1;
    private static final int STEP_ACTIVITY = 2;
    private static final int STEP_BATTERY = 3;

    private final ActivityResultLauncher<String[]> multiLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), r -> next());
    private final ActivityResultLauncher<String> singleLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), r -> next());
    private final ActivityResultLauncher<Intent> activityLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), r -> next());

    private int[] steps;
    private int index;

    private ImageView icon;
    private TextView stepText;
    private TextView title;
    private TextView body;

    /** True kalau masih ada izin yang belum diberikan. */
    public static boolean hasPendingSteps(Context context) {
        return !buildSteps(context).isEmpty();
    }

    private static List<Integer> buildSteps(Context context) {
        List<Integer> list = new ArrayList<>();
        if (!granted(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
            list.add(STEP_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !granted(context, Manifest.permission.POST_NOTIFICATIONS)) {
            list.add(STEP_NOTIFICATION);
        }
        // Langkah hanya dihitung kalau HP punya Step Counter (setting "Hitung langkah" default nyala).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && SensorAvailability.of(context).stepCounter
                && !granted(context, Manifest.permission.ACTIVITY_RECOGNITION)) {
            list.add(STEP_ACTIVITY);
        }
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(context.getPackageName())) {
            list.add(STEP_BATTERY);
        }
        return list;
    }

    private static boolean granted(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            steps = savedInstanceState.getIntArray(KEY_STEPS);
            index = savedInstanceState.getInt(KEY_INDEX);
        } else {
            List<Integer> list = buildSteps(requireContext());
            steps = new int[list.size()];
            for (int i = 0; i < steps.length; i++) {
                steps[i] = list.get(i);
            }
            index = 0;
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putIntArray(KEY_STEPS, steps);
        outState.putInt(KEY_INDEX, index);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_permission, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        icon = view.findViewById(R.id.perm_icon);
        stepText = view.findViewById(R.id.perm_step);
        title = view.findViewById(R.id.perm_title);
        body = view.findViewById(R.id.perm_body);
        view.findViewById(R.id.perm_allow).setOnClickListener(v -> request());
        view.findViewById(R.id.perm_skip).setOnClickListener(v -> next());
        if (index >= steps.length) {
            finish();
        } else {
            render();
        }
    }

    private void render() {
        stepText.setText(getString(R.string.perm_step, index + 1, steps.length));
        renderProgress();
        switch (steps[index]) {
            case STEP_LOCATION:
                show(R.drawable.ic_location, R.string.perm_location_title, R.string.perm_location_body);
                break;
            case STEP_NOTIFICATION:
                show(R.drawable.ic_notification, R.string.perm_notification_title,
                        R.string.perm_notification_body);
                break;
            case STEP_ACTIVITY:
                show(R.drawable.ic_run, R.string.perm_activity_title, R.string.perm_activity_body);
                break;
            default:
                show(R.drawable.ic_battery, R.string.perm_battery_title, R.string.perm_battery_body);
        }
    }

    private void show(int iconRes, int titleRes, int bodyRes) {
        icon.setImageResource(iconRes);
        title.setText(titleRes);
        body.setText(bodyRes);
    }

    private void request() {
        switch (steps[index]) {
            case STEP_LOCATION:
                multiLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION});
                break;
            case STEP_NOTIFICATION:
                singleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                break;
            case STEP_ACTIVITY:
                singleLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION);
                break;
            default:
                requestBatteryExemption();
        }
    }

    private void requestBatteryExemption() {
        Intent direct = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + requireContext().getPackageName()));
        try {
            activityLauncher.launch(direct);
        } catch (ActivityNotFoundException e) {
            try {
                activityLauncher.launch(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (ActivityNotFoundException e2) {
                next();
            }
        }
    }

    private void next() {
        index++;
        if (index >= steps.length) {
            finish();
        } else if (getView() != null) {
            render();
        }
    }

    private void finish() {
        new AppPrefs(requireContext()).setConsentGiven(true);
        Navigator.of(this).onConsentFinished();
    }

    /** Batang langkah: yang sudah dan sedang dijalani magenta, sisanya abu. */
    private void renderProgress() {
        View root = getView();
        if (root == null) {
            return;
        }
        android.widget.LinearLayout bar = root.findViewById(R.id.perm_progress);
        bar.removeAllViews();
        int gap = getResources().getDimensionPixelSize(R.dimen.space_xs);
        for (int i = 0; i < steps.length; i++) {
            View seg = new View(requireContext());
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i > 0) {
                lp.setMarginStart(gap);
            }
            seg.setBackgroundResource(R.drawable.bg_step_bar);
            seg.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    androidx.core.content.ContextCompat.getColor(requireContext(),
                            i <= index ? R.color.brand : R.color.outline)));
            bar.addView(seg, lp);
        }
    }
}
