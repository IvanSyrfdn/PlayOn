package com.example.playon.service;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.Build;
import android.widget.Toast;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

import com.example.playon.MainActivity;
import com.example.playon.R;
import com.example.playon.coach.RunCoach;
import com.example.playon.domain.RecoveredRun;
import com.example.playon.model.Route;
import com.example.playon.data.LocationRepository;
import com.example.playon.data.RouteRepository;
import com.example.playon.data.RunRepository;
import com.example.playon.data.SettingsRepository;
import com.example.playon.db.RouteEntity;
import com.example.playon.db.RunEntity;
import com.example.playon.db.TrackPointEntity;
import com.example.playon.domain.PaceCalculator;
import com.example.playon.domain.RunFormat;
import com.example.playon.domain.RunLength;
import com.example.playon.domain.RunSession;
import com.example.playon.domain.TrackSmoother;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.RecordSettings;
import com.example.playon.model.RunPlan;
import com.example.playon.model.RunSnapshot;
import com.example.playon.sensor.RunSensors;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.ArrayList;
import java.util.List;

/**
 * Foreground Service yang merekam lari, supaya tetap jalan saat layar mati (plan master bagian 8).
 * Menggabungkan GPS (Fused Location, 1 detik) dan sensor ke {@link RunSession}, mengirim kondisi
 * terbaru ke {@link RunSessionStore}, dan menulis TrackPoint ke Room tiap 10 titik atau 30 detik.
 * Semua kerja di main thread; tulis ke Room lewat thread database di RunRepository.
 */
public class RunTrackingService extends Service implements RunSensors.Listener {

    public static final String ACTION_START = "com.example.playon.run.START";
    public static final String ACTION_PAUSE = "com.example.playon.run.PAUSE";
    public static final String ACTION_RESUME = "com.example.playon.run.RESUME";
    public static final String ACTION_FINISH = "com.example.playon.run.FINISH";
    public static final String ACTION_DISCARD = "com.example.playon.run.DISCARD";
    public static final String ACTION_RECOVER = "com.example.playon.run.RECOVER";
    public static final String EXTRA_RUN_ID = "run_id";

    /**
     * Progres lari. Importance default (bukan low) supaya tidak masuk bagian "Silent" yang
     * tertutup dan tetap tampil di lock screen; suara dan getar dimatikan di channel.
     */
    private static final String CHANNEL_RUN = "run_progress";
    /** Channel lama (importance low) dari build sebelumnya, dihapus. */
    private static final String OLD_CHANNEL_RUN = "run";
    private static final String CHANNEL_REMINDER = "run_reminder";
    private static final int NOTIF_RUN = 1001;
    private static final int NOTIF_REMINDER = 1002;

    private static final long LOCATION_INTERVAL_MS = 1000;
    private static final long TICK_MS = 1000;
    private static final int FLUSH_EVERY_POINTS = 10;
    private static final long FLUSH_EVERY_MS = 30_000;
    /** Batas wake lock, berjaga-jaga kalau service tidak berhenti dengan benar. */
    private static final long WAKE_LOCK_MAX_MS = 6 * 60 * 60 * 1000L;

    // ------------------------------------------------------------------ API untuk layar

    /** Mulai lari dengan rencana di RunSessionStore. App harus sedang terlihat. */
    public static void start(Context context) {
        Intent i = new Intent(context, RunTrackingService.class).setAction(ACTION_START);
        ContextCompat.startForegroundService(context, i);
    }

    /** Kirim perintah ke service yang sedang jalan (pause, lanjut, selesai, buang). */
    /** Lanjutkan run RUNNING yang tertinggal (Task 17). App harus sedang terlihat. */
    public static void recover(Context context, long runId) {
        Intent i = new Intent(context, RunTrackingService.class).setAction(ACTION_RECOVER)
                .putExtra(EXTRA_RUN_ID, runId);
        ContextCompat.startForegroundService(context, i);
    }

    public static void send(Context context, String action) {
        context.startService(new Intent(context, RunTrackingService.class).setAction(action));
    }

    // ------------------------------------------------------------------ state

    private final RunSessionStore store = RunSessionStore.get();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<TrackPointEntity> buffer = new ArrayList<>();

    private RunRepository runRepo;
    private RunSensors sensors;
    private FusedLocationProviderClient locationClient;
    private PowerManager.WakeLock wakeLock;

    @Nullable private RunSession session;
    @Nullable private RunEntity run;
    @Nullable private RunCoach coach;
    private long runId;
    /** Selesai ditekan sebelum id run dari database diketahui. */
    private boolean finishPending;
    private boolean discardPending;
    private long lastFlushMs;
    private int publishedTrackSize = -1;
    private boolean locationActive;
    /** Sedang memuat run yang terputus dari database. */
    private boolean recovering;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            onTick();
            handler.postDelayed(this, TICK_MS);
        }
    };

    private final LocationCallback locationCallback = new LocationCallback() {
        @Override
        public void onLocationResult(@NonNull LocationResult result) {
            for (Location loc : result.getLocations()) {
                onLocation(loc);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        runRepo = new RunRepository(this);
        sensors = new RunSensors(this);
        locationClient = LocationServices.getFusedLocationProviderClient(this);
        createChannels();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_START.equals(action)) {
            begin();
        } else if (ACTION_RECOVER.equals(action)) {
            recover(intent.getLongExtra(EXTRA_RUN_ID, 0));
        } else if (session == null) {
            // Perintah untuk lari yang sudah tidak ada (misalnya tombol notifikasi lama).
            if (!recovering) {
                stopSelf();
            }
        } else if (ACTION_PAUSE.equals(action)) {
            session.pause(System.currentTimeMillis());
            onStateChanged();
        } else if (ACTION_RESUME.equals(action)) {
            session.resume(System.currentTimeMillis());
            onStateChanged();
        } else if (ACTION_FINISH.equals(action)) {
            end(false);
        } else if (ACTION_DISCARD.equals(action)) {
            end(true);
        }
        // Kalau proses dimatikan sistem, sesi di memori hilang. Pemulihan dari Room (P1) yang
        // menangani run berstatus RUNNING, jadi service tidak perlu dihidupkan ulang kosong.
        return START_NOT_STICKY;
    }

    // ------------------------------------------------------------------ mulai

    private boolean enterForeground() {
        try {
            ServiceCompat.startForeground(this, NOTIF_RUN, buildNotification(null),
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                            ? ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : 0);
            return true;
        } catch (RuntimeException e) {
            // Android 14+: tanpa izin lokasi, foreground service jenis lokasi ditolak.
            store.onError(R.string.record_error_location);
            stopSelf();
            return false;
        }
    }

    private RunSession.Config buildConfig(RecordSettings settings) {
        RunSession.Config config = new RunSession.Config();
        config.autoPause = settings.autoPause;
        config.autoPauseDelayS = settings.autoPauseDelayS;
        config.hasAccelerometer = sensors.hasAccelerometer();
        config.hasBarometer = sensors.hasBarometer();
        config.countSteps = settings.countSteps && sensors.hasStepCounter();
        return config;
    }

    private void begin() {
        if (session != null || recovering) {
            return;   // sudah jalan
        }
        long now = System.currentTimeMillis();
        if (!enterForeground()) {
            return;
        }
        RecordSettings settings = new SettingsRepository(this).load();
        RunSession.Config config = buildConfig(settings);
        session = new RunSession(config);
        session.start(now);

        RunPlan plan = store.currentPlan();
        coach = new RunCoach(this, settings, plan);
        run = new RunEntity();
        run.startTs = now;
        run.steps = -1;
        if (plan != null) {
            run.targetDistM = plan.targetDistM;
            run.targetTimeS = plan.targetTimeS;
            if (plan.route != null && plan.route.id > 0) {
                run.routeId = plan.route.id;
                new RouteRepository(this).markUsed(plan.route.id);
            }
        }
        insertRun(plan);
        if (startTracking(config, now, true)) {
            coach.onStart();
        }
    }

    /** Wake lock, GPS, sensor, dan detak per detik. False kalau GPS tidak bisa dipakai. */
    private boolean startTracking(RunSession.Config config, long now, boolean fresh) {
        acquireWakeLock();
        if (!startLocation()) {
            store.onError(R.string.record_error_location);
            if (fresh) {
                end(true);   // belum ada data: tidak perlu disimpan
            } else {
                // Lari yang dipulihkan tetap RUNNING di database, bisa dicoba lagi nanti.
                session = null;
                run = null;
                runId = 0;
                stopTracking();
                finishService(0);
            }
            return false;
        }
        sensors.start(this, config.countSteps, handler);
        lastFlushMs = now;
        publishedTrackSize = -1;
        store.setStatus(RunSessionStore.Status.RUNNING);
        handler.removeCallbacks(tick);
        handler.post(tick);
        return true;
    }

    // ------------------------------------------------------------------ pemulihan (Task 17)

    /** Lanjutkan run berstatus RUNNING yang tertinggal karena app dimatikan sistem. */
    private void recover(long id) {
        if (session != null || recovering || id <= 0) {
            return;
        }
        if (!enterForeground()) {
            return;
        }
        recovering = true;
        runRepo.getRun(id, entity -> {
            if (entity == null || !RunEntity.STATUS_RUNNING.equals(entity.status)) {
                recovering = false;
                store.onError(R.string.recover_failed);
                finishService(0);
                return;
            }
            runRepo.getPoints(id, points -> {
                if (entity.routeId == null) {
                    resumeRun(entity, points, null);
                } else {
                    new RouteRepository(this).getRoute(entity.routeId,
                            route -> resumeRun(entity, points, route));
                }
            });
        });
    }

    private void resumeRun(RunEntity entity, @Nullable List<TrackPointEntity> points,
                           @Nullable Route route) {
        recovering = false;
        long now = System.currentTimeMillis();
        RecordSettings settings = new SettingsRepository(this).load();
        RunSession.Config config = buildConfig(settings);
        // Langkah sebelum app mati tidak tersimpan, jadi lari yang dipulihkan tanpa langkah.
        config.countSteps = false;
        RecoveredRun previous = RecoveredRun.of(points);
        session = new RunSession(config);
        session.restore(previous);
        session.start(now);

        RunPlan plan = null;
        if (route != null || entity.targetDistM > 0) {
            plan = RunPlan.forRoute(route, entity.targetDistM, entity.targetTimeS);
        }
        store.setPlan(plan);
        run = entity;
        run.steps = -1;
        runId = entity.id;
        coach = new RunCoach(this, settings, plan);
        coach.skipTo(previous.distanceM, previous.durationS);
        if (startTracking(config, now, false)) {
            coach.onResumed();
        }
    }
    /** Simpan rute yang belum ada di database dulu (rute baru dari ORS), lalu buat run. */
    private void insertRun(@Nullable RunPlan plan) {
        RunEntity entity = run;
        if (plan != null && plan.hasRoute() && plan.route.id <= 0) {
            new RouteRepository(this).insert(plan.route, RouteEntity.SOURCE_GENERATED, routeId -> {
                if (routeId != null && routeId > 0) {
                    entity.routeId = routeId;
                }
                insertRunEntity(entity);
            });
        } else {
            insertRunEntity(entity);
        }
    }

    private void insertRunEntity(RunEntity entity) {
        runRepo.startRun(entity, id -> {
            if (id == null || id <= 0) {
                // Tidak ada user login: tidak bisa menyimpan.
                store.onError(R.string.record_error_save);
                if (session != null) {
                    abortWithoutSaving();
                }
                return;
            }
            runId = id;
            entity.id = id;
            if (finishPending) {
                completeEnd(discardPending);
            } else {
                flush(true);
            }
        });
    }

    @SuppressLint("MissingPermission")
    private boolean startLocation() {
        if (!LocationRepository.hasPermission(this)) {
            return false;
        }
        LocationRequest request = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, LOCATION_INTERVAL_MS)
                .setMinUpdateIntervalMillis(LOCATION_INTERVAL_MS)
                .setWaitForAccurateLocation(false)
                .build();
        try {
            locationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());
            locationActive = true;
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    private void stopLocation() {
        if (locationActive) {
            locationClient.removeLocationUpdates(locationCallback);
            locationActive = false;
        }
    }

    // ------------------------------------------------------------------ input

    private void onLocation(Location loc) {
        if (session == null) {
            return;
        }
        long now = System.currentTimeMillis();
        long ts = loc.getTime();
        if (ts <= 0 || Math.abs(ts - now) > 60_000) {
            ts = now;   // jam GPS tidak masuk akal: pakai jam HP
        }
        double alt = loc.hasAltitude() ? loc.getAltitude() : Double.NaN;
        double speed = loc.hasSpeed() ? loc.getSpeed() : Double.NaN;
        float acc = loc.hasAccuracy() ? loc.getAccuracy() : Float.NaN;
        RunSession.State before = session.getState();
        TrackPointEntity p = session.onLocation(loc.getLatitude(), loc.getLongitude(), alt, acc,
                speed, ts);
        if (p != null) {
            buffer.add(p);
            if (buffer.size() >= FLUSH_EVERY_POINTS) {
                flush(false);
            }
            if (coach != null && session.getState() == RunSession.State.RUNNING) {
                coach.onLocation(p.lat, p.lon, now);
            }
        }
        if (session.getState() != before) {
            onStateChanged();
        } else {
            publish();
        }
    }

    @Override
    public void onStill(boolean still, long nowMs) {
        if (session == null) {
            return;
        }
        RunSession.State before = session.getState();
        session.onStill(still, nowMs);
        if (session.getState() != before) {
            onStateChanged();
        }
    }

    @Override
    public void onStepCounter(long total, long nowMs) {
        if (session != null) {
            session.onStepCounter(total, nowMs);
        }
    }

    @Override
    public void onPressureAltitude(double altitudeM, long nowMs) {
        if (session != null) {
            session.onPressureAltitude(altitudeM);
        }
    }

    private void onTick() {
        if (session == null) {
            return;
        }
        long now = System.currentTimeMillis();
        RunSession.State before = session.getState();
        session.tick(now);
        if (session.getState() != before) {
            onStateChanged();
        } else {
            publish();
            updateNotification();
        }
        if (coach != null && session.getState() == RunSession.State.RUNNING) {
            coach.onProgress(session.getDistanceM(), (int) (session.getDurationMs(now) / 1000));
        }
        if (session.consumePauseReminder(now)) {
            showPauseReminder();
        }
        if (now - lastFlushMs >= FLUSH_EVERY_MS) {
            flush(true);
        }
    }

    /** Pause atau lanjut (manual maupun otomatis). */
    private void onStateChanged() {
        if (session == null) {
            return;
        }
        if (session.getState() == RunSession.State.RUNNING) {
            NotificationManagerCompat.from(this).cancel(NOTIF_REMINDER);
            store.setStatus(RunSessionStore.Status.RUNNING);
            if (coach != null) {
                coach.onResumed();
            }
        } else if (session.getState() == RunSession.State.PAUSED) {
            store.setStatus(RunSessionStore.Status.PAUSED);
            flush(true);   // titik sebelum pause aman di database
            if (coach != null) {
                coach.onPaused(session.isAutoPaused());
            }
        }
        publish();
        updateNotification();
    }

    private void publish() {
        if (session == null) {
            return;
        }
        RunSnapshot s = session.snapshot(System.currentTimeMillis());
        s.offRoute = coach != null && coach.isOffRoute();
        List<GeoPoint> track = null;
        int size = session.getTrack().size();
        if (size != publishedTrackSize) {
            publishedTrackSize = size;
            track = TrackSmoother.smooth(session.getTrack());
        }
        store.publish(s, track);
    }

    // ------------------------------------------------------------------ simpan

    private void flush(boolean force) {
        if (runId <= 0 || buffer.isEmpty()) {
            if (force) {
                lastFlushMs = System.currentTimeMillis();
            }
            return;
        }
        for (TrackPointEntity p : buffer) {
            p.runId = runId;
        }
        runRepo.insertPoints(buffer);   // RunRepository menyalin list sebelum dikirim ke thread db
        buffer.clear();
        lastFlushMs = System.currentTimeMillis();
    }

    // ------------------------------------------------------------------ selesai

    private void end(boolean discard) {
        if (session == null) {
            return;
        }
        long now = System.currentTimeMillis();
        session.finish(now);
        if (!discard && !RunLength.canSave(session.getDistanceM(), session.getDurationMs(now) / 1000)) {
            // Selesai dari notifikasi untuk lari yang terlalu pendek: tidak disimpan.
            discard = true;
            Toast.makeText(this, R.string.record_too_short_toast, Toast.LENGTH_LONG).show();
        }
        stopTracking();
        if (runId <= 0) {
            // Insert run belum kembali dari database: selesaikan setelah id diketahui.
            finishPending = true;
            discardPending = discard;
            return;
        }
        completeEnd(discard);
    }

    private void completeEnd(boolean discard) {
        RunSession s = session;
        RunEntity entity = run;
        if (s == null || entity == null) {
            return;
        }
        long id = runId;
        if (discard) {
            buffer.clear();
            runRepo.deleteRun(id, v -> { });
            finishService(0);
            return;
        }
        flush(true);
        entity.endTs = System.currentTimeMillis();
        entity.actualDistM = s.getDistanceM();
        entity.durationS = (int) (s.getDurationMs(entity.endTs) / 1000);
        entity.steps = s.getSteps();
        entity.elevGainM = s.getElevationGainM();
        if (coach != null) {
            coach.onFinish(entity.actualDistM, entity.durationS);
        }
        // finishRun antre di thread db setelah insertPoints, jadi semua titik sudah tersimpan.
        runRepo.finishRun(entity, v -> finishService(id));
    }

    /** Gagal membuat run di database: berhenti tanpa menyimpan apa pun. */
    private void abortWithoutSaving() {
        if (session != null) {
            session.finish(System.currentTimeMillis());
        }
        stopTracking();
        finishService(0);
    }

    private void releaseCoach() {
        if (coach != null) {
            coach.release();
            coach = null;
        }
    }

    private void stopTracking() {
        handler.removeCallbacks(tick);
        stopLocation();
        sensors.stop();
        NotificationManagerCompat.from(this).cancel(NOTIF_REMINDER);
    }

    private void finishService(long savedRunId) {
        session = null;
        run = null;
        runId = 0;
        finishPending = false;
        discardPending = false;
        buffer.clear();
        releaseCoach();
        releaseWakeLock();
        store.onFinished(savedRunId);
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        // Dimatikan saat lari masih jalan (jarang): simpan titik yang tersisa. Run tetap
        // berstatus RUNNING dan ditawarkan untuk dipulihkan saat app dibuka lagi (P1).
        if (session != null) {
            stopTracking();
            flush(true);
            session = null;
            store.reset();
        }
        releaseCoach();
        releaseWakeLock();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ------------------------------------------------------------------ wake lock

    private void acquireWakeLock() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm == null || (wakeLock != null && wakeLock.isHeld())) {
            return;
        }
        // Supaya sensor dan hitungan waktu tetap jalan saat layar mati.
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PlayOn:run");
        wakeLock.setReferenceCounted(false);
        wakeLock.acquire(WAKE_LOCK_MAX_MS);
    }

    private void releaseWakeLock() {
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        wakeLock = null;
    }

    // ------------------------------------------------------------------ notifikasi

    private void createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel run = new NotificationChannel(CHANNEL_RUN,
                getString(R.string.notif_channel_run), NotificationManager.IMPORTANCE_DEFAULT);
        run.setSound(null, null);
        run.enableVibration(false);
        run.setShowBadge(false);
        run.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        NotificationChannel reminder = new NotificationChannel(CHANNEL_REMINDER,
                getString(R.string.notif_channel_reminder), NotificationManager.IMPORTANCE_HIGH);
        reminder.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.deleteNotificationChannel(OLD_CHANNEL_RUN);
        nm.createNotificationChannel(run);
        nm.createNotificationChannel(reminder);
    }

    private PendingIntent openAppIntent() {
        Intent open = new Intent(this, MainActivity.class)
                .setAction(MainActivity.ACTION_OPEN_RECORD)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent actionIntent(String action, int requestCode) {
        Intent i = new Intent(this, RunTrackingService.class).setAction(action);
        return PendingIntent.getService(this, requestCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification buildNotification(@Nullable RunSnapshot s) {
        boolean paused = s != null && s.paused;
        String title;
        if (s == null) {
            title = getString(R.string.notif_run_starting);
        } else if (s.autoPaused) {
            title = getString(R.string.notif_run_auto_paused);
        } else if (paused) {
            title = getString(R.string.notif_run_paused);
        } else {
            title = getString(R.string.notif_run_running);
        }
        String text = s == null ? getString(R.string.notif_run_waiting_gps)
                : getString(R.string.notif_run_stats, RunFormat.duration(s.durationS),
                RunFormat.km(s.distanceM), PaceCalculator.format(s.avgPaceSecPerKm));

        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CHANNEL_RUN)
                .setSmallIcon(R.drawable.ic_stat_run)
                .setColor(ContextCompat.getColor(this, R.color.brand))
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openAppIntent())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setShowWhen(false)
                .setCategory(NotificationCompat.CATEGORY_WORKOUT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE);
        if (s != null) {
            if (paused) {
                b.addAction(R.drawable.ic_notif_play, getString(R.string.record_resume),
                        actionIntent(ACTION_RESUME, 1));
            } else {
                b.addAction(R.drawable.ic_notif_pause, getString(R.string.record_pause),
                        actionIntent(ACTION_PAUSE, 2));
            }
            b.addAction(R.drawable.ic_notif_stop, getString(R.string.record_finish),
                    actionIntent(ACTION_FINISH, 3));
        }
        return b.build();
    }

    @SuppressLint("MissingPermission")
    private void updateNotification() {
        if (session == null || !NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            return;
        }
        NotificationManagerCompat.from(this).notify(NOTIF_RUN,
                buildNotification(session.snapshot(System.currentTimeMillis())));
    }

    @SuppressLint("MissingPermission")
    private void showPauseReminder() {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            return;
        }
        Notification n = new NotificationCompat.Builder(this, CHANNEL_REMINDER)
                .setSmallIcon(R.drawable.ic_stat_run)
                .setColor(ContextCompat.getColor(this, R.color.brand))
                .setContentTitle(getString(R.string.notif_reminder_title))
                .setContentText(getString(R.string.notif_reminder_body))
                .setContentIntent(openAppIntent())
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(R.drawable.ic_notif_play, getString(R.string.record_resume),
                        actionIntent(ACTION_RESUME, 4))
                .addAction(R.drawable.ic_notif_stop, getString(R.string.record_finish),
                        actionIntent(ACTION_FINISH, 5))
                .build();
        NotificationManagerCompat.from(this).notify(NOTIF_REMINDER, n);
    }
}
