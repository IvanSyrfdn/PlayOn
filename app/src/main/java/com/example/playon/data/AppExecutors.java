package com.example.playon.data;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Thread untuk database dan pekerjaan berat, plus jalan kembali ke main thread. */
public final class AppExecutors {

    /** Satu thread supaya urutan tulis ke Room terjaga (misalnya startRun lalu insertPoints). */
    private static final ExecutorService DB = Executors.newSingleThreadExecutor();
    private static final ExecutorService WORK = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppExecutors() {
    }

    public static void db(Runnable r) {
        DB.execute(r);
    }

    /** Pekerjaan CPU yang bukan database, misalnya hash password atau mengecilkan foto. */
    public static void work(Runnable r) {
        WORK.execute(r);
    }

    public static void main(Runnable r) {
        MAIN.post(r);
    }

    /** Jalankan supplier di thread database, lalu kirim hasilnya ke callback di main thread. */
    public static <T> void dbThenMain(Supplier<T> supplier, Callback<T> callback) {
        DB.execute(() -> {
            T value = supplier.get();
            if (callback != null) {
                MAIN.post(() -> callback.onResult(value));
            }
        });
    }

    /** java.util.function.Supplier butuh API 24, ini versi kecil sendiri supaya jelas. */
    public interface Supplier<T> {
        T get();
    }
}
