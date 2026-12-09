package com.example.playon.sensor;

import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;

/** Sensor apa saja yang ada di HP ini. getDefaultSensor bisa null, jadi selalu cek di sini dulu. */
public final class SensorAvailability {

    public final boolean gps;
    public final boolean accelerometer;
    public final boolean magnetometer;
    public final boolean stepCounter;
    public final boolean barometer;

    private SensorAvailability(boolean gps, boolean accelerometer, boolean magnetometer,
                               boolean stepCounter, boolean barometer) {
        this.gps = gps;
        this.accelerometer = accelerometer;
        this.magnetometer = magnetometer;
        this.stepCounter = stepCounter;
        this.barometer = barometer;
    }

    public static SensorAvailability of(Context context) {
        SensorManager sm = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        boolean gps = context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS);
        if (sm == null) {
            return new SensorAvailability(gps, false, false, false, false);
        }
        return new SensorAvailability(
                gps,
                sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null,
                sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null,
                sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null,
                sm.getDefaultSensor(Sensor.TYPE_PRESSURE) != null);
    }
}
