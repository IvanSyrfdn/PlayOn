package com.example.playon.coach.gemini;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.Path;

/** Gemini REST generateContent. Hanya dipakai oleh GeminiClient. */
public interface GeminiApi {

    @POST("v1beta/models/{model}:generateContent")
    Call<GeminiResponse> generate(@Header("x-goog-api-key") String apiKey,
                                  @Path("model") String model,
                                  @Body GeminiRequest body);
}
