package com.example.playon.ui.map;

import android.hardware.SensorManager;

import androidx.annotation.NonNull;

import org.maplibre.android.location.CompassEngine;
import org.maplibre.android.location.CompassListener;

import java.util.ArrayList;
import java.util.List;

/**
 * Pengganti kompas bawaan MapLibre. Arah hadap diisi dari CompassLiveData milik app
 * (magnetometer + accelerometer), jadi kerucut arah di peta benar-benar dari sensor app.
 */
final class AppCompassEngine implements CompassEngine {

    private final List<CompassListener> listeners = new ArrayList<>();
    private float lastHeading;

    void update(float heading) {
        lastHeading = heading;
        for (CompassListener l : new ArrayList<>(listeners)) {
            l.onCompassChanged(heading);
        }
    }

    @Override
    public void addCompassListener(@NonNull CompassListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
            listener.onCompassChanged(lastHeading);
        }
    }

    @Override
    public void removeCompassListener(@NonNull CompassListener listener) {
        listeners.remove(listener);
    }

    @Override
    public float getLastHeading() {
        return lastHeading;
    }

    @Override
    public int getLastAccuracySensorStatus() {
        return SensorManager.SENSOR_STATUS_ACCURACY_HIGH;
    }
}
