package com.example.playon.data.ors;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.Header;
import retrofit2.http.POST;

/** OpenRouteService. Hanya dipakai oleh RouteRepository. */
public interface OrsApi {

    /** Rute jalan kaki. Dengan options.round_trip, ORS membuat rute loop dari satu titik. */
    @POST("v2/directions/foot-walking/geojson")
    Call<OrsResponse> footWalking(@Header("Authorization") String apiKey, @Body OrsRequest body);
}
