package com.example.playon.ui.common;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.playon.data.LocationRepository;
import com.google.android.gms.common.api.ResolvableApiException;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationSettingsRequest;
import com.google.android.gms.location.Priority;

/**
 * Minta pengguna menyalakan lokasi HP lewat dialog bawaan Google Play Services ("Aktifkan
 * lokasi", satu ketukan tanpa pindah ke Pengaturan). Kalau dialog itu tidak tersedia, halaman
 * pengaturan lokasi yang dibuka.
 *
 * <p>Buat sebagai field Fragment (sebelum {@code onCreate}), karena mendaftarkan
 * ActivityResultLauncher.
 */
public final class LocationSettingsPrompt {

    /** Dialog otomatis hanya sekali per proses app, supaya tidak mengganggu setiap ganti tab. */
    private static boolean askedThisSession;

    private final Fragment fragment;
    private final Runnable onEnabled;
    private final ActivityResultLauncher<IntentSenderRequest> launcher;

    public LocationSettingsPrompt(@NonNull Fragment fragment, @NonNull Runnable onEnabled) {
        this.fragment = fragment;
        this.onEnabled = onEnabled;
        launcher = fragment.registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(), result -> {
                    if (result.getResultCode() == Activity.RESULT_OK) {
                        onEnabled.run();
                    }
                });
    }

    /** Tanya kalau lokasi mati dan belum pernah ditanyakan sejak app dibuka. */
    public void askOnce() {
        if (!askedThisSession) {
            ask();
        }
    }

    /** Tanya kalau lokasi mati (misalnya tombol lokasi saya atau Start ditekan). */
    public void ask() {
        Context context = fragment.getContext();
        if (context == null || LocationRepository.isLocationEnabled(context)) {
            return;
        }
        askedThisSession = true;
        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000)
                .build();
        LocationSettingsRequest settings = new LocationSettingsRequest.Builder()
                .addLocationRequest(request)
                .setAlwaysShow(true)
                .build();
        LocationServices.getSettingsClient(context).checkLocationSettings(settings)
                .addOnSuccessListener(r -> {
                    if (fragment.isAdded()) {
                        onEnabled.run();
                    }
                })
                .addOnFailureListener(e -> {
                    if (!fragment.isAdded()) {
                        return;
                    }
                    if (e instanceof ResolvableApiException) {
                        try {
                            launcher.launch(new IntentSenderRequest.Builder(
                                    ((ResolvableApiException) e).getResolution()).build());
                            return;
                        } catch (RuntimeException ignored) {
                            // Jatuh ke halaman pengaturan.
                        }
                    }
                    openSettings();
                });
    }

    private void openSettings() {
        try {
            fragment.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        } catch (RuntimeException ignored) {
            // Tidak ada halaman pengaturan lokasi: tidak ada yang bisa dilakukan.
        }
    }
}
