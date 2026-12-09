package com.example.playon.ui.record;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.playon.R;
import com.example.playon.data.SettingsRepository;
import com.example.playon.model.RecordSettings;
import com.example.playon.sensor.SensorAvailability;
import com.example.playon.ui.Navigator;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * Setting Record (plan master bagian 9), disimpan per akun. Setiap perubahan langsung disimpan.
 * Navigasi suara belokan per belokan (P2) belum ditampilkan.
 */
public class RecordSettingsFragment extends Fragment {

    private static final int[] DELAY_BUTTON_IDS = {
            R.id.settings_delay_5, R.id.settings_delay_10, R.id.settings_delay_30};

    private SettingsRepository repo;
    private RecordSettings settings;
    private MaterialSwitch countSteps;

    private final ActivityResultLauncher<String> activityPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) {
                    settings.countSteps = false;
                    repo.save(settings);
                    countSteps.setChecked(false);
                    Toast.makeText(requireContext(), R.string.settings_steps_denied,
                            Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_record_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repo = new SettingsRepository(requireContext());
        settings = repo.load();
        view.findViewById(R.id.settings_back).setOnClickListener(v -> Navigator.of(this).back());

        bindSwitch(view, R.id.settings_keep_screen_on, settings.keepScreenOn,
                (b, on) -> settings.keepScreenOn = on);

        View delayRow = view.findViewById(R.id.settings_auto_pause_delay_row);
        delayRow.setVisibility(settings.autoPause ? View.VISIBLE : View.GONE);
        bindSwitch(view, R.id.settings_auto_pause, settings.autoPause, (b, on) -> {
            settings.autoPause = on;
            delayRow.setVisibility(on ? View.VISIBLE : View.GONE);
        });

        MaterialButtonToggleGroup delays = view.findViewById(R.id.settings_auto_pause_delay);
        for (int i = 0; i < DELAY_BUTTON_IDS.length; i++) {
            Button b = view.findViewById(DELAY_BUTTON_IDS[i]);
            b.setText(getString(R.string.settings_seconds, RecordSettings.AUTO_PAUSE_CHOICES_S[i]));
            if (RecordSettings.AUTO_PAUSE_CHOICES_S[i] == settings.autoPauseDelayS) {
                delays.check(DELAY_BUTTON_IDS[i]);
            }
        }
        delays.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            for (int i = 0; i < DELAY_BUTTON_IDS.length; i++) {
                if (DELAY_BUTTON_IDS[i] == checkedId) {
                    settings.autoPauseDelayS = RecordSettings.AUTO_PAUSE_CHOICES_S[i];
                    repo.save(settings);
                }
            }
        });

        // Hitung langkah hanya muncul kalau HP punya Step Counter.
        boolean hasStepCounter = SensorAvailability.of(requireContext()).stepCounter;
        view.findViewById(R.id.settings_count_steps_row)
                .setVisibility(hasStepCounter ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.settings_count_steps_divider)
                .setVisibility(hasStepCounter ? View.VISIBLE : View.GONE);
        countSteps = bindSwitch(view, R.id.settings_count_steps, settings.countSteps, (b, on) -> {
            settings.countSteps = on;
            if (on && needsActivityPermission()) {
                activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION);
            }
        });

        bindSwitch(view, R.id.settings_audio_cues, settings.audioCues,
                (b, on) -> settings.audioCues = on);
        bindSwitch(view, R.id.settings_voice_coach, settings.voiceCoach,
                (b, on) -> settings.voiceCoach = on);
        bindSwitch(view, R.id.settings_off_route, settings.offRouteAlert,
                (b, on) -> settings.offRouteAlert = on);
        bindSwitch(view, R.id.settings_voice_nav, settings.voiceNavigation,
                (b, on) -> settings.voiceNavigation = on);
    }

    private boolean needsActivityPermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED;
    }

    /** Pasang nilai awal switch, lalu simpan setiap kali diubah. Seluruh baris bisa diketuk. */
    private MaterialSwitch bindSwitch(View root, @IdRes int id, boolean initial,
                                      CompoundButton.OnCheckedChangeListener onChange) {
        MaterialSwitch s = root.findViewById(id);
        s.setChecked(initial);
        s.setOnCheckedChangeListener((b, on) -> {
            onChange.onCheckedChanged(b, on);
            repo.save(settings);
        });
        View row = (View) s.getParent();
        row.setOnClickListener(v -> s.toggle());
        return s;
    }
}
