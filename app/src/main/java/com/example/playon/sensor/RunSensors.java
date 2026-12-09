package com.example.playon.sensor;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.playon.domain.StillnessDetector;

/**
 * Sensor selama lari (selain GPS dan kompas): accelerometer untuk deteksi diam, Step Counter
 * untuk langkah, dan barometer untuk ketinggian. Sensor yang tidak ada di HP dilewati tanpa
 * error (getDefaultSensor bisa null). Semua callback dikirim di thread milik Handler yang diberikan.
 */
public class RunSensors implements SensorEventListener {

    /** Penerima data sensor. Waktu dalam epoch millis. */
    public interface Listener {
        /** Dipanggil saat status diam berubah, dan sesekali untuk menyegarkan. */
        void onStill(boolean still, long nowMs);

        /** Total langkah dari Step Counter (sejak HP dinyalakan). */
        void onStepCounter(long total, long nowMs);

        /** Ketinggian dari tekanan udara, dalam meter. */
        void onPressureAltitude(double altitudeM, long nowMs);
    }

    /** Kirim ulang status diam paling cepat tiap ini, supaya service tidak dibanjiri event. */
    private static final long STILL_REPORT_MS = 500;

    private final SensorManager sensorManager;
    @Nullable private final Sensor accelerometer;
    @Nullable private final Sensor stepCounter;
    @Nullable private final Sensor barometer;
    private final StillnessDetector stillness = new StillnessDetector();

    @Nullable private Listener listener;
    private boolean lastStill;
    private long lastStillReport = -1;

    public RunSensors(Context context) {
        sensorManager = (SensorManager) context.getApplicationContext()
                .getSystemService(Context.SENSOR_SERVICE);
        accelerometer = get(Sensor.TYPE_ACCELEROMETER);
        barometer = get(Sensor.TYPE_PRESSURE);
        stepCounter = canUseStepCounter(context) ? get(Sensor.TYPE_STEP_COUNTER) : null;
    }

    @Nullable
    private Sensor get(int type) {
        return sensorManager == null ? null : sensorManager.getDefaultSensor(type);
    }

    /** Android 10 ke atas butuh izin Aktivitas fisik untuk Step Counter. */
    public static boolean canUseStepCounter(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                || ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }

    public boolean hasAccelerometer() {
        return accelerometer != null;
    }

    public boolean hasStepCounter() {
        return stepCounter != null;
    }

    public boolean hasBarometer() {
        return barometer != null;
    }

    /**
     * Mulai mendengarkan.
     *
     * @param useSteps false kalau setting "Hitung langkah" dimatikan
     */
    public void start(Listener listener, boolean useSteps, Handler handler) {
        stop();
        this.listener = listener;
        stillness.reset();
        lastStillReport = -1;
        if (sensorManager == null) {
            return;
        }
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer,
                    SensorManager.SENSOR_DELAY_UI, handler);
        }
        if (useSteps && stepCounter != null) {
            sensorManager.registerListener(this, stepCounter,
                    SensorManager.SENSOR_DELAY_NORMAL, handler);
        }
        if (barometer != null) {
            sensorManager.registerListener(this, barometer,
                    SensorManager.SENSOR_DELAY_NORMAL, handler);
        }
    }

    public void stop() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
        listener = null;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        Listener l = listener;
        if (l == null) {
            return;
        }
        long now = System.currentTimeMillis();
        switch (event.sensor.getType()) {
            case Sensor.TYPE_ACCELEROMETER:
                boolean still = stillness.add(event.values[0], event.values[1], event.values[2], now);
                if (still != lastStill || lastStillReport < 0 || now - lastStillReport >= STILL_REPORT_MS) {
                    lastStill = still;
                    lastStillReport = now;
                    l.onStill(still, now);
                }
                break;
            case Sensor.TYPE_STEP_COUNTER:
                l.onStepCounter((long) event.values[0], now);
                break;
            case Sensor.TYPE_PRESSURE:
                float altitude = SensorManager.getAltitude(
                        SensorManager.PRESSURE_STANDARD_ATMOSPHERE, event.values[0]);
                l.onPressureAltitude(altitude, now);
                break;
            default:
                break;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Tidak dipakai.
    }
}
