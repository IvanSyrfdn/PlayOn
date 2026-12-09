package com.example.playon.sensor;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import androidx.lifecycle.LiveData;

import com.example.playon.domain.HeadingMath;

/**
 * Arah hadap HP (derajat dari utara sejati) dari Magnetometer + Accelerometer lewat
 * SensorManager.getRotationMatrix. Sengaja tidak memakai Rotation Vector supaya pemakaian
 * magnetometer terlihat jelas. Tidak pernah mengirim nilai kalau salah satu sensor tidak ada.
 */
public class CompassLiveData extends LiveData<Float> implements SensorEventListener {

    /** Penghalus nilai mentah sensor (low-pass). */
    private static final float RAW_ALPHA = 0.2f;
    /** Penghalus arah akhir. */
    private static final double HEADING_ALPHA = 0.2;
    /** Kirim nilai baru hanya kalau berubah minimal sebesar ini, supaya peta tidak digambar terus. */
    private static final double MIN_CHANGE_DEG = 1.0;

    private final SensorManager sensorManager;
    private final Sensor accelerometer;
    private final Sensor magnetometer;

    private final float[] gravity = new float[3];
    private final float[] geomagnetic = new float[3];
    private final float[] rotation = new float[9];
    private final float[] orientation = new float[3];
    private boolean hasGravity;
    private boolean hasGeomagnetic;
    private double smoothed = Double.NaN;
    private double lastSent = Double.NaN;
    private volatile float declination;

    public CompassLiveData(Context context) {
        sensorManager = (SensorManager) context.getApplicationContext()
                .getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensorManager == null ? null
                : sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        magnetometer = sensorManager == null ? null
                : sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
    }

    public boolean isAvailable() {
        return accelerometer != null && magnetometer != null;
    }

    /** Koreksi utara magnetis ke utara sejati (dari GeomagneticField di lokasi pengguna). */
    public void setDeclination(float degrees) {
        declination = degrees;
    }

    @Override
    protected void onActive() {
        if (!isAvailable()) {
            return;
        }
        hasGravity = false;
        hasGeomagnetic = false;
        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        sensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI);
    }

    @Override
    protected void onInactive() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            lowPass(event.values, gravity, hasGravity);
            hasGravity = true;
        } else if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            lowPass(event.values, geomagnetic, hasGeomagnetic);
            hasGeomagnetic = true;
        }
        if (!hasGravity || !hasGeomagnetic) {
            return;
        }
        if (!SensorManager.getRotationMatrix(rotation, null, gravity, geomagnetic)) {
            return;   // HP jatuh bebas atau medan magnet tidak terbaca
        }
        SensorManager.getOrientation(rotation, orientation);
        double azimuth = HeadingMath.normalize(Math.toDegrees(orientation[0]) + declination);
        smoothed = Double.isNaN(smoothed) ? azimuth
                : HeadingMath.smooth(smoothed, azimuth, HEADING_ALPHA);
        if (Double.isNaN(lastSent) || Math.abs(HeadingMath.delta(lastSent, smoothed)) >= MIN_CHANGE_DEG) {
            lastSent = smoothed;
            setValue((float) smoothed);
        }
    }

    private static void lowPass(float[] input, float[] output, boolean initialized) {
        for (int i = 0; i < 3; i++) {
            output[i] = initialized ? output[i] + RAW_ALPHA * (input[i] - output[i]) : input[i];
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Kalibrasi kompas tidak ditangani khusus.
    }
}
