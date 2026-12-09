package com.example.playon.domain;

import com.example.playon.db.TrackPointEntity;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.RunSnapshot;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Satu sesi lari: menggabungkan GPS dan sensor menjadi jarak, waktu, pace, langkah, dan elevation
 * gain (plan master bagian 7 dan 8). Logika murni tanpa class Android, jadi semua waktu diberikan
 * dari luar (epoch millis) dan bisa dites.
 *
 * <p>Aturan utama:
 * <ul>
 *   <li>titik dengan akurasi &gt; 25 m dibuang;</li>
 *   <li>titik yang menghasilkan kecepatan &gt; 12 m/s dari titik sebelumnya dibuang;</li>
 *   <li>saat diam, perpindahan &lt; 3 m diabaikan;</li>
 *   <li>auto-pause kalau accelerometer diam dan kecepatan GPS &lt; 0,5 m/s selama ambang waktu,
 *       lanjut sendiri setelah bergerak lagi 3 detik;</li>
 *   <li>setiap pause menambah nomor segmen. Jarak dan waktu di antara segmen tidak dihitung.</li>
 * </ul>
 */
public final class RunSession {

    public static final float MAX_ACCURACY_M = 25f;
    public static final double MAX_SPEED_MPS = 12.0;
    public static final double JITTER_M = 3.0;
    public static final double STILL_SPEED_MPS = 0.5;
    public static final long RESUME_AFTER_MOVING_MS = 3_000;
    public static final long PAUSE_REMINDER_MS = 120_000;
    /** Kecepatan GPS lebih tua dari ini dianggap tidak diketahui. */
    public static final long SPEED_MAX_AGE_MS = 5_000;
    /** Jendela untuk pace saat ini. */
    public static final long CURRENT_PACE_WINDOW_MS = 20_000;
    /** Pace rata-rata baru ditampilkan setelah jarak ini, supaya tidak muncul angka aneh di awal. */
    public static final double MIN_DIST_FOR_AVG_PACE_M = 50;
    /** Pace saat ini butuh minimal jarak ini dalam jendela. */
    public static final double MIN_DIST_FOR_CURRENT_PACE_M = 10;

    public enum State { IDLE, RUNNING, PAUSED, FINISHED }

    /** Pengaturan yang dibaca sekali saat lari dimulai. */
    public static final class Config {
        public boolean autoPause = true;
        public int autoPauseDelayS = 10;
        public boolean hasAccelerometer = true;
        public boolean hasBarometer;
        /** HP punya Step Counter dan setting "Hitung langkah" nyala. */
        public boolean countSteps;
    }

    private final Config config;
    private final StepTracker stepTracker = new StepTracker();
    private final ElevationGainCalculator elevation;

    private State state = State.IDLE;
    private boolean autoPaused;
    private int segment;

    // Waktu bergerak
    private long activeMs;
    private long activeSince = -1;
    private long pausedAt = -1;
    private boolean pauseReminderSent;

    // Jarak dan titik
    private double distanceM;
    /** Elevation gain dari bagian lari sebelum dipulihkan (Task 17). */
    private double restoredElevGainM;
    private TrackPointEntity lastAccepted;
    private final List<GeoPoint> track = new ArrayList<>();
    /** (waktu, jarak kumulatif) titik yang diterima di segmen sekarang, untuk pace saat ini. */
    private final ArrayDeque<double[]> paceWindow = new ArrayDeque<>();

    // Fix GPS terakhir yang akurasinya cukup (untuk posisi di peta dan kecepatan)
    private boolean hasLocation;
    private double lastLat;
    private double lastLon;
    private float lastAccuracy = Float.NaN;
    private long lastFixTs = -1;          // fix apa pun, untuk status GPS
    private long lastGoodFixTs = -1;      // fix yang akurasinya cukup, untuk kecepatan
    private double lastSpeedMps = Double.NaN;
    private long lastSpeedTs = -1;

    // Deteksi diam dan bergerak
    private boolean accelStill;
    private long stationarySince = -1;
    private long movingSince = -1;

    public RunSession(Config config) {
        this.config = config;
        elevation = config.hasBarometer
                ? ElevationGainCalculator.forBarometer()
                : ElevationGainCalculator.forGps();
    }

    // ------------------------------------------------------------------ kontrol

    /**
     * Melanjutkan lari yang terputus (Task 17): isi jarak, waktu, dan jejak dari data tersimpan
     * sebelum {@link #start(long)}. Titik baru masuk ke segmen berikutnya, jadi celah selama app
     * mati tidak dihitung sebagai jarak atau waktu.
     */
    public void restore(RecoveredRun previous) {
        if (state != State.IDLE) {
            return;
        }
        distanceM = previous.distanceM;
        activeMs = previous.durationS * 1000L;
        track.clear();
        track.addAll(previous.track);
        segment = previous.lastSegment + 1;
        restoredElevGainM = previous.elevGainM;
    }

    public void start(long nowMs) {
        if (state != State.IDLE) {
            return;
        }
        state = State.RUNNING;
        activeSince = nowMs;
    }

    /** Pause manual. Tidak lanjut sendiri. */
    public void pause(long nowMs) {
        if (state == State.RUNNING) {
            enterPause(nowMs, false);
        } else if (state == State.PAUSED && autoPaused) {
            autoPaused = false;   // jadi pause manual: tidak lanjut otomatis lagi
        }
    }

    public void resume(long nowMs) {
        if (state != State.PAUSED) {
            return;
        }
        state = State.RUNNING;
        autoPaused = false;
        activeSince = nowMs;
        pausedAt = -1;
        pauseReminderSent = false;
        stationarySince = -1;
        movingSince = -1;
        // Segmen baru: titik pertama setelah pause tidak disambung ke titik sebelum pause.
        lastAccepted = null;
        paceWindow.clear();
        elevation.resetBaseline();
    }

    public void finish(long nowMs) {
        if (state == State.RUNNING) {
            activeMs += Math.max(0, nowMs - activeSince);
        }
        state = State.FINISHED;
        autoPaused = false;
    }

    private void enterPause(long atMs, boolean auto) {
        activeMs += Math.max(0, atMs - activeSince);
        state = State.PAUSED;
        autoPaused = auto;
        pausedAt = atMs;
        pauseReminderSent = false;
        movingSince = -1;
        segment++;
    }

    // ------------------------------------------------------------------ input

    /**
     * Satu fix GPS.
     *
     * @param altitudeM ketinggian GPS, NaN kalau tidak ada
     * @param speedMps  kecepatan dari GPS, NaN kalau tidak ada (dihitung dari fix sebelumnya)
     * @return titik yang diterima dan perlu disimpan, atau null kalau dibuang
     */
    public TrackPointEntity onLocation(double lat, double lon, double altitudeM, float accuracyM,
                                       double speedMps, long tsMs) {
        if (Float.isNaN(accuracyM) || accuracyM > MAX_ACCURACY_M) {
            lastAccuracy = accuracyM;   // tetap dicatat supaya status GPS lemah terlihat
            lastFixTs = tsMs;
            return null;
        }
        double speed = speedMps;
        if ((Double.isNaN(speed) || speed < 0) && hasLocation && tsMs > lastGoodFixTs) {
            speed = GeoUtils.haversineM(lastLat, lastLon, lat, lon) / ((tsMs - lastGoodFixTs) / 1000.0);
        }
        hasLocation = true;
        lastLat = lat;
        lastLon = lon;
        lastAccuracy = accuracyM;
        lastFixTs = tsMs;
        lastGoodFixTs = tsMs;
        if (!Double.isNaN(speed) && speed >= 0) {
            lastSpeedMps = speed;
            lastSpeedTs = tsMs;
        }
        evaluateMotion(tsMs);

        if (state != State.RUNNING) {
            return null;
        }
        double addM = 0;
        if (lastAccepted != null) {
            double d = GeoUtils.haversineM(lastAccepted.lat, lastAccepted.lon, lat, lon);
            double dt = (tsMs - lastAccepted.ts) / 1000.0;
            if (dt <= 0) {
                return null;
            }
            if (d / dt > MAX_SPEED_MPS) {
                return null;   // loncat
            }
            if (d < JITTER_M && isStationary(tsMs)) {
                return null;   // goyangan GPS saat diam
            }
            addM = d;
        }
        distanceM += addM;

        TrackPointEntity p = new TrackPointEntity();
        p.lat = lat;
        p.lon = lon;
        p.alt = altitudeM;
        p.ts = tsMs;
        p.accuracy = accuracyM;
        p.segment = segment;
        lastAccepted = p;
        track.add(new GeoPoint(lat, lon));
        paceWindow.addLast(new double[]{tsMs, distanceM});

        if (!config.hasBarometer && !Double.isNaN(altitudeM)) {
            elevation.add(altitudeM);
        }
        return p;
    }

    /** Hasil deteksi diam dari accelerometer. */
    public void onStill(boolean still, long nowMs) {
        accelStill = still;
        evaluateMotion(nowMs);
    }

    /** Nilai mentah Step Counter (total sejak HP dinyalakan). */
    public void onStepCounter(long sensorTotal, long nowMs) {
        if (config.countSteps) {
            stepTracker.onSensorTotal(sensorTotal, nowMs, state == State.RUNNING);
        }
    }

    /** Ketinggian dari barometer (meter). Hanya dipakai kalau HP punya barometer. */
    public void onPressureAltitude(double altitudeM) {
        if (config.hasBarometer && state == State.RUNNING) {
            elevation.add(altitudeM);
        }
    }

    /** Dipanggil tiap detik supaya auto-pause tetap jalan walau tidak ada fix GPS baru. */
    public void tick(long nowMs) {
        evaluateMotion(nowMs);
    }

    // ------------------------------------------------------------------ auto-pause

    private boolean speedKnown(long nowMs) {
        return lastSpeedTs >= 0 && nowMs - lastSpeedTs <= SPEED_MAX_AGE_MS;
    }

    /** Diam: accelerometer diam (kalau ada) dan kecepatan GPS rendah atau tidak diketahui. */
    private boolean isStationary(long nowMs) {
        boolean slow = !speedKnown(nowMs) || lastSpeedMps < STILL_SPEED_MPS;
        if (config.hasAccelerometer) {
            return accelStill && slow;
        }
        // Tanpa accelerometer: hanya dari kecepatan GPS, dan kecepatannya harus diketahui.
        return speedKnown(nowMs) && lastSpeedMps < STILL_SPEED_MPS;
    }

    private boolean isMoving(long nowMs) {
        boolean fast = speedKnown(nowMs) && lastSpeedMps >= STILL_SPEED_MPS;
        return fast || (config.hasAccelerometer && !accelStill);
    }

    private void evaluateMotion(long nowMs) {
        if (state == State.RUNNING) {
            movingSince = -1;
            if (!config.autoPause) {
                stationarySince = -1;
                return;
            }
            if (isStationary(nowMs)) {
                if (stationarySince < 0) {
                    stationarySince = nowMs;
                }
                if (nowMs - stationarySince >= config.autoPauseDelayS * 1000L) {
                    // Waktu diam sebelum pause terdeteksi juga tidak dihitung.
                    enterPause(Math.max(activeSince, stationarySince), true);
                    stationarySince = -1;
                }
            } else {
                stationarySince = -1;
            }
        } else if (state == State.PAUSED && autoPaused) {
            if (isMoving(nowMs)) {
                if (movingSince < 0) {
                    movingSince = nowMs;
                }
                if (nowMs - movingSince >= RESUME_AFTER_MOVING_MS) {
                    resume(nowMs);
                }
            } else {
                movingSince = -1;
            }
        }
    }

    // ------------------------------------------------------------------ output

    public State getState() {
        return state;
    }

    public boolean isAutoPaused() {
        return state == State.PAUSED && autoPaused;
    }

    public int getSegment() {
        return segment;
    }

    public double getDistanceM() {
        return distanceM;
    }

    public long getDurationMs(long nowMs) {
        return state == State.RUNNING ? activeMs + Math.max(0, nowMs - activeSince) : activeMs;
    }

    public int getSteps() {
        return config.countSteps ? stepTracker.getSteps() : -1;
    }

    public double getElevationGainM() {
        return restoredElevGainM + elevation.getGainM();
    }

    /** Titik yang diterima, urut waktu, untuk jejak di peta. */
    public List<GeoPoint> getTrack() {
        return Collections.unmodifiableList(track);
    }

    /** True sekali per pause, setelah 2 menit dalam keadaan pause. */
    public boolean consumePauseReminder(long nowMs) {
        if (state == State.PAUSED && !pauseReminderSent && pausedAt >= 0
                && nowMs - pausedAt >= PAUSE_REMINDER_MS) {
            pauseReminderSent = true;
            return true;
        }
        return false;
    }

    public double currentPaceSecPerKm(long nowMs) {
        if (state != State.RUNNING) {
            return Double.NaN;
        }
        while (paceWindow.size() > 1 && nowMs - paceWindow.peekFirst()[0] > CURRENT_PACE_WINDOW_MS) {
            paceWindow.removeFirst();
        }
        if (paceWindow.isEmpty()) {
            return Double.NaN;
        }
        double[] first = paceWindow.peekFirst();
        double spanS = (nowMs - first[0]) / 1000.0;
        double distM = distanceM - first[1];
        if (spanS <= 0 || distM < MIN_DIST_FOR_CURRENT_PACE_M) {
            return Double.NaN;
        }
        return spanS / (distM / 1000.0);
    }

    public double avgPaceSecPerKm(long nowMs) {
        if (distanceM < MIN_DIST_FOR_AVG_PACE_M) {
            return Double.NaN;
        }
        return (getDurationMs(nowMs) / 1000.0) / (distanceM / 1000.0);
    }

    public boolean isGpsReady(long nowMs) {
        return lastFixTs >= 0
                && nowMs - lastFixTs <= GpsReadiness.MAX_FIX_AGE_MS
                && !Float.isNaN(lastAccuracy)
                && lastAccuracy <= GpsReadiness.READY_ACCURACY_M;
    }

    public RunSnapshot snapshot(long nowMs) {
        RunSnapshot s = new RunSnapshot();
        s.distanceM = distanceM;
        s.durationS = (int) (getDurationMs(nowMs) / 1000);
        s.currentPaceSecPerKm = currentPaceSecPerKm(nowMs);
        s.avgPaceSecPerKm = avgPaceSecPerKm(nowMs);
        s.steps = getSteps();
        s.cadenceSpm = config.countSteps && state == State.RUNNING
                ? stepTracker.cadenceSpm(nowMs) : -1;
        s.elevGainM = getElevationGainM();
        s.paused = state == State.PAUSED;
        s.autoPaused = isAutoPaused();
        s.segment = segment;
        s.offRoute = false;   // diisi RunTrackingService dari RunCoach
        s.gpsReady = isGpsReady(nowMs);
        s.hasLocation = hasLocation;
        s.lat = lastLat;
        s.lon = lastLon;
        s.accuracyM = lastAccuracy;
        return s;
    }
}
