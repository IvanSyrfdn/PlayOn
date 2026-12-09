package com.example.playon.coach.gemini;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.playon.BuildConfig;
import com.example.playon.data.AppExecutors;
import com.example.playon.data.Callback;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Call;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Satu pintu ke Gemini (plan master bagian 10): timeout 10 detik, nama model sebagai konstanta.
 * Hanya dipanggil oleh {@link com.example.playon.coach.AiCoach}; layar tidak memanggil ini.
 */
public final class GeminiClient {

    /** Model Gemini yang dipakai app. Ganti di sini saja. */
    public static final String MODEL = "gemini-3.5-flash-lite";
    /** Batas waktu satu panggilan, dari mulai sampai jawaban lengkap. */
    public static final int TIMEOUT_S = 10;

    private static final String TAG = "Gemini";
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/";
    private static volatile GeminiApi api;
    /** Model menolak thinkingConfig (HTTP 400): panggilan berikutnya tanpa itu. */
    private static volatile boolean thinkingRejected;

    /** Jenis kegagalan, untuk memilih pesan atau teks cadangan. */
    public enum Error {
        /** GEMINI_KEY belum diisi di local.properties. */
        NO_KEY,
        /** Tidak ada internet atau melewati batas waktu. */
        OFFLINE,
        /** HTTP 429: kuota per menit atau per hari habis. */
        QUOTA,
        /** Jawaban kosong, diblokir, atau error lain. */
        FAILED
    }

    /** Teks jawaban, atau jenis kegagalan. */
    public static final class Result {
        @Nullable public final String text;
        @Nullable public final Error error;

        private Result(@Nullable String text, @Nullable Error error) {
            this.text = text;
            this.error = error;
        }

        public boolean isOk() {
            return text != null;
        }
    }

    /** Panggilan yang sedang berjalan; bisa dibatalkan saat layar ditutup. */
    public static final class Request {
        @Nullable private Call<GeminiResponse> call;
        private boolean cancelled;

        synchronized void set(Call<GeminiResponse> c) {
            call = c;
            if (cancelled) {
                c.cancel();
            }
        }

        public synchronized boolean isCancelled() {
            return cancelled;
        }

        public synchronized void cancel() {
            cancelled = true;
            if (call != null) {
                call.cancel();
            }
        }
    }

    private GeminiClient() {
    }

    public static boolean hasKey() {
        String key = BuildConfig.GEMINI_KEY;
        return key != null && !key.trim().isEmpty();
    }

    /**
     * Minta jawaban teks. Callback dipanggil sekali di main thread, kecuali dibatalkan.
     *
     * @param json true untuk jawaban JSON (AI search)
     */
    public static Request generate(String system, String prompt, boolean json,
                                   @NonNull Callback<Result> callback) {
        Request request = new Request();
        if (!hasKey()) {
            AppExecutors.main(() -> callback.onResult(new Result(null, Error.NO_KEY)));
            return request;
        }
        send(BuildConfig.GEMINI_KEY.trim(), system, prompt, json, request, callback);
        return request;
    }

    private static void send(String key, String system, String prompt, boolean json,
                             Request request, Callback<Result> callback) {
        boolean withThinking = !thinkingRejected;
        Call<GeminiResponse> call = api().generate(key, MODEL,
                GeminiRequest.of(system, prompt, json, withThinking));
        request.set(call);
        if (request.isCancelled()) {
            return;
        }
        call.enqueue(new retrofit2.Callback<GeminiResponse>() {
            @Override
            public void onResponse(@NonNull Call<GeminiResponse> c,
                                   @NonNull Response<GeminiResponse> response) {
                if (request.isCancelled()) {
                    return;
                }
                if (!response.isSuccessful()) {
                    String body = errorBody(response);
                    if (response.code() == 400 && withThinking && body.contains("thinking")) {
                        thinkingRejected = true;
                        send(key, system, prompt, json, request, callback);
                        return;
                    }
                    Log.w(TAG, "HTTP " + response.code() + ": " + body);
                    callback.onResult(new Result(null,
                            response.code() == 429 ? Error.QUOTA : Error.FAILED));
                    return;
                }
                String text = response.body() == null ? null : response.body().text();
                if (text == null) {
                    Log.w(TAG, "Jawaban kosong");
                    callback.onResult(new Result(null, Error.FAILED));
                    return;
                }
                Log.d(TAG, "OK (" + text.length() + " karakter)");
                callback.onResult(new Result(text, null));
            }

            @Override
            public void onFailure(@NonNull Call<GeminiResponse> c, @NonNull Throwable t) {
                if (!request.isCancelled()) {
                    Log.w(TAG, "Gagal: " + t);
                    callback.onResult(new Result(null, t instanceof java.io.IOException
                            ? Error.OFFLINE : Error.FAILED));
                }
            }
        });
    }

    private static GeminiApi api() {
        if (api == null) {
            synchronized (GeminiClient.class) {
                if (api == null) {
                    OkHttpClient http = new OkHttpClient.Builder()
                            .callTimeout(TIMEOUT_S, TimeUnit.SECONDS)
                            .build();
                    api = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
                            .client(http)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build()
                            .create(GeminiApi.class);
                }
            }
        }
        return api;
    }

    /** Pesan error untuk log. Key dikirim lewat header, jadi tidak ikut tercetak. */
    private static String errorBody(Response<?> response) {
        try (okhttp3.ResponseBody b = response.errorBody()) {
            return b == null ? "" : b.string();
        } catch (java.io.IOException | RuntimeException e) {
            return "";
        }
    }
}
