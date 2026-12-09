package com.example.playon.service;

import androidx.annotation.MainThread;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.model.GeoPoint;
import com.example.playon.model.RunPlan;
import com.example.playon.model.RunSnapshot;
import com.example.playon.ui.common.Event;

import java.util.Collections;
import java.util.List;

/**
 * Jembatan antara RunTrackingService dan layar. Service menulis kondisi lari terbaru ke sini,
 * layar Record membacanya. Satu instance per proses; semua setter dipanggil di main thread.
 */
public final class RunSessionStore {

    /** Kondisi service. */
    public enum Status { IDLE, RUNNING, PAUSED }

    private static final RunSessionStore INSTANCE = new RunSessionStore();

    private final MutableLiveData<Status> status = new MutableLiveData<>(Status.IDLE);
    /** Null berarti belum ada lari: layar menampilkan angka nol. */
    private final MutableLiveData<RunSnapshot> snapshot = new MutableLiveData<>(null);
    private final MutableLiveData<List<GeoPoint>> track =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<RunPlan> plan = new MutableLiveData<>();
    private final MutableLiveData<Event<Long>> finished = new MutableLiveData<>();
    private final MutableLiveData<Event<Integer>> errors = new MutableLiveData<>();
    private final MutableLiveData<String> coachLine = new MutableLiveData<>(null);

    private RunSessionStore() {
    }

    public static RunSessionStore get() {
        return INSTANCE;
    }

    // ------------------------------------------------------------------ dibaca layar

    public LiveData<Status> status() {
        return status;
    }

    /** True kalau ada lari yang sedang berjalan atau di-pause. */
    public boolean isActive() {
        Status s = status.getValue();
        return s == Status.RUNNING || s == Status.PAUSED;
    }

    public LiveData<RunSnapshot> snapshot() {
        return snapshot;
    }

    /** Jejak lari yang sudah dihaluskan untuk peta. */
    public LiveData<List<GeoPoint>> track() {
        return track;
    }

    /** Rute dan target yang dipilih untuk lari berikutnya (atau yang sedang berjalan). */
    public LiveData<RunPlan> plan() {
        return plan;
    }

    @Nullable
    public RunPlan currentPlan() {
        return plan.getValue();
    }

    /** Id run yang baru selesai dan tersimpan, untuk membuka Summary. */
    public LiveData<Event<Long>> finished() {
        return finished;
    }

    /** Pesan error (resource string) dari service, misalnya izin lokasi dicabut. */
    public LiveData<Event<Integer>> errors() {
        return errors;
    }

    /** Ringkasan coach terakhir (split per km) untuk kartu "COACH" di Record; null kalau belum ada. */
    public LiveData<String> coachLine() {
        return coachLine;
    }

    @MainThread
    public void setCoachLine(@Nullable String line) {
        coachLine.setValue(line);
    }

    // ------------------------------------------------------------------ ditulis

    /** Pilih rute dan target sebelum Start. Null untuk lari bebas. Diabaikan selama lari. */
    @MainThread
    public void setPlan(@Nullable RunPlan newPlan) {
        if (!isActive()) {
            plan.setValue(newPlan);
        }
    }

    @MainThread
    void setStatus(Status s) {
        status.setValue(s);
    }

    @MainThread
    void publish(RunSnapshot s, @Nullable List<GeoPoint> newTrack) {
        snapshot.setValue(s);
        if (newTrack != null) {
            track.setValue(newTrack);
        }
    }

    @MainThread
    void onFinished(long runId) {
        reset();
        if (runId > 0) {
            finished.setValue(new Event<>(runId));
        }
    }

    @MainThread
    void onError(int messageRes) {
        errors.setValue(new Event<>(messageRes));
    }

    /** Kembali ke keadaan awal setelah lari selesai atau dibuang. */
    @MainThread
    void reset() {
        status.setValue(Status.IDLE);
        snapshot.setValue(null);
        track.setValue(Collections.emptyList());
        plan.setValue(null);
        coachLine.setValue(null);
    }
}
