package com.example.playon.data;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;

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

    public boolean hasPermission() {
        return hasPermission(appContext);
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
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
            start();
        }

        @Override
        protected void onInactive() {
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
