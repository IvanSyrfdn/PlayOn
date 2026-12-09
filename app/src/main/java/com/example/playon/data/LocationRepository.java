package com.example.playon.data;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/**
 * Lokasi untuk layar di luar sesi lari (peta Maps, Record sebelum Start).
 * Selama lari, lokasi hanya diambil oleh RunTrackingService supaya tidak dobel.
 */
public class LocationRepository {

    private static final long INTERVAL_MS = 2000;

    private final Context appContext;
    private final LocationLiveData live;

    public LocationRepository(Context context) {
        appContext = context.getApplicationContext();
        live = new LocationLiveData(appContext);
    }

    /** Posisi lebih tua dari ini (misalnya getLastLocation dari tempat lain) tidak dipakai. */
    static final long FRESH_MAX_AGE_MS = 2 * 60_000L;
    /** Akurasi longgar: lokasi Wi-Fi di dalam gedung masih boleh untuk titik awal rute saran. */
    static final float FRESH_MAX_ACCURACY_M = 200f;

    /**
     * True kalau posisi masih baru dan cukup akurat untuk titik awal rute. Posisi pertama dari
     * {@link #location()} bisa berupa lokasi terakhir yang tersimpan di HP, yang bisa berjam-jam
     * lalu dan di tempat lain.
     */
    public static boolean isFresh(@NonNull Location l) {
        long ageMs = (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1_000_000L;
        return ageMs <= FRESH_MAX_AGE_MS
                && (!l.hasAccuracy() || l.getAccuracy() <= FRESH_MAX_ACCURACY_M);
    }

    public boolean hasPermission() {
        return hasPermission(appContext);
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** True kalau lokasi HP (layanan lokasi di pengaturan cepat) menyala. */
    public static boolean isLocationEnabled(Context context) {
        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        return lm != null && LocationManagerCompat.isLocationEnabled(lm);
    }

    public boolean isLocationEnabled() {
        return isLocationEnabled(appContext);
    }

    /**
     * Lokasi HP menyala atau mati, diperbarui selama {@link #location()} punya observer aktif.
     * Saat lokasi dinyalakan lagi, permintaan lokasi diulang sendiri.
     */
    public LiveData<Boolean> locationEnabled() {
        return live.enabled;
    }

    /** Update lokasi selama ada observer aktif. Akurasi tidak difilter; peta menampilkannya. */
    public LiveData<Location> location() {
        return live;
    }

    /** Panggil setelah izin lokasi baru diberikan supaya update langsung mulai. */
    public void restart() {
        live.restart();
    }

    private static final class LocationLiveData extends LiveData<Location> {

        private final Context context;
        private final FusedLocationProviderClient client;
        private boolean requesting;
        final MutableLiveData<Boolean> enabled = new MutableLiveData<>();
        private boolean receiverRegistered;

        /**
         * Lokasi HP dimatikan atau dinyalakan. Permintaan yang dibuat saat lokasi mati tidak selalu
         * jalan lagi di semua HP setelah lokasi dinyalakan, jadi permintaannya diulang.
         */
        private final BroadcastReceiver providersReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent intent) {
                boolean now = isLocationEnabled(context);
                Boolean before = enabled.getValue();
                enabled.setValue(now);
                if (now && !Boolean.TRUE.equals(before)) {
                    stop();
                    start();
                }
            }
        };

        private final LocationCallback callback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult result) {
                Location last = result.getLastLocation();
                if (last != null) {
                    setValue(last);
                }
            }
        };

        LocationLiveData(Context context) {
            this.context = context;
            client = LocationServices.getFusedLocationProviderClient(context);
        }

        @Override
        protected void onActive() {
            enabled.setValue(isLocationEnabled(context));
            if (!receiverRegistered) {
                ContextCompat.registerReceiver(context, providersReceiver,
                        new IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
                        ContextCompat.RECEIVER_NOT_EXPORTED);
                receiverRegistered = true;
            }
            start();
        }

        @Override
        protected void onInactive() {
            if (receiverRegistered) {
                context.unregisterReceiver(providersReceiver);
                receiverRegistered = false;
            }
            stop();
        }

        void restart() {
            if (hasActiveObservers()) {
                stop();
                start();
            }
        }

        @SuppressWarnings("MissingPermission")
        private void start() {
            if (requesting || !hasPermission(context)) {
                return;
            }
            try {
                client.getLastLocation().addOnSuccessListener(loc -> {
                    if (loc != null && getValue() == null) {
                        setValue(loc);
                    }
                });
                LocationRequest request = new LocationRequest.Builder(
                        Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MS)
                        .setMinUpdateIntervalMillis(1000)
                        .build();
                client.requestLocationUpdates(request, callback, Looper.getMainLooper());
                requesting = true;
            } catch (SecurityException e) {
                requesting = false;   // izin dicabut di antara cek dan request
            }
        }

        private void stop() {
            if (requesting) {
                client.removeLocationUpdates(callback);
                requesting = false;
            }
        }
    }
}
