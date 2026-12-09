package com.example.playon.data.ors;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Satu instance Retrofit untuk ORS. */
public final class OrsClient {

    /** api.openrouteservice.org ditutup November 2026 (HTTP 410); penggantinya api.heigit.org. */
    private static final String BASE_URL = "https://api.heigit.org/openrouteservice/";
    private static volatile OrsApi api;

    private OrsClient() {
    }

    public static OrsApi get() {
        if (api == null) {
            synchronized (OrsClient.class) {
                if (api == null) {
                    OkHttpClient http = new OkHttpClient.Builder()
                            .connectTimeout(10, TimeUnit.SECONDS)
                            .readTimeout(20, TimeUnit.SECONDS)
                            .build();
                    api = new Retrofit.Builder()
                            .baseUrl(BASE_URL)
                            .client(http)
                            .addConverterFactory(GsonConverterFactory.create())
                            .build()
                            .create(OrsApi.class);
                }
            }
        }
        return api;
    }
}
