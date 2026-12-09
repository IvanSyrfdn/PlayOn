package com.example.playon.ui.route;

import android.app.Application;
import android.location.Location;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.R;
import com.example.playon.coach.AiCoach;
import com.example.playon.coach.gemini.GeminiClient;
import com.example.playon.data.CoachRepository;
import com.example.playon.data.SuggestionRepository;
import com.example.playon.domain.AiQuery;
import com.example.playon.model.RouteSuggestion;
import java.util.List;
import com.example.playon.data.LocationRepository;
import com.example.playon.data.RouteRepository;
import com.example.playon.data.RouteRequest;
import com.example.playon.model.GeoPoint;
import com.example.playon.model.RunPlan;
import com.example.playon.service.RunSessionStore;
import com.example.playon.ui.common.Event;


/** State Pilih Rute: lokasi awal, status request ORS, dan hasilnya. */
public class RoutePickerViewModel extends AndroidViewModel {

    private final LocationRepository locationRepo;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Integer>> error = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> done = new MutableLiveData<>();

    private final MutableLiveData<Boolean> searching = new MutableLiveData<>(false);
    private final MutableLiveData<Event<AiQuery>> searchResult = new MutableLiveData<>();
    private final SuggestionRepository suggestions;

    @Nullable private Location lastLocation;
    @Nullable private RouteRequest call;
    @Nullable private GeminiClient.Request aiCall;
    private boolean suggestionsNearUser;

    public RoutePickerViewModel(@NonNull Application app) {
        super(app);
        locationRepo = new LocationRepository(app);
        suggestions = SuggestionRepository.get(app);
        suggestions.refresh(null);
    }

    public LiveData<List<RouteSuggestion>> suggestions() {
        return suggestions.suggestions();
    }

    public LiveData<Boolean> searching() {
        return searching;
    }

    /** Target hasil AI search, untuk mengisi form lalu membuat rute. */
    public LiveData<Event<AiQuery>> searchResult() {
        return searchResult;
    }

    /** AI search: parser dulu, Gemini kalau kalimatnya tidak menyebut jarak. */
    public void search(String text) {
        if (text == null || text.trim().isEmpty() || Boolean.TRUE.equals(searching.getValue())
                || Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        searching.setValue(true);
        new CoachRepository(getApplication()).preRun(0, 0, facts ->
                aiCall = AiCoach.parseQuery(text.trim(), facts.avgPaceSecPerKm, r -> {
                    aiCall = null;
                    searching.setValue(false);
                    if (r.query.hasDistance()) {
                        searchResult.setValue(new Event<>(r.query));
                    } else {
                        error.setValue(new Event<>(r.error == GeminiClient.Error.QUOTA
                                ? R.string.ai_error_quota
                                : r.error == GeminiClient.Error.OFFLINE
                                ? R.string.ai_error_offline : R.string.maps_query_unknown));
                    }
                }));
    }

    public LiveData<Location> location() {
        return locationRepo.location();
    }

    public boolean hasLocationPermission() {
        return locationRepo.hasPermission();
    }

    public void onLocation(@Nullable Location location) {
        if (location != null) {
            lastLocation = location;
            if (!suggestionsNearUser && LocationRepository.isFresh(location)) {
                // Rute loop saran dibuat dari posisi pertama yang didapat.
                suggestionsNearUser = true;
                suggestions.refresh(new GeoPoint(location.getLatitude(), location.getLongitude()));
            }
        }
    }

    public LiveData<Boolean> loading() {
        return loading;
    }

    public LiveData<Event<Integer>> error() {
        return error;
    }

    public LiveData<Event<Boolean>> done() {
        return done;
    }

    /** Rencana yang sedang dipilih, untuk mengisi form dengan target terakhir. */
    @Nullable
    public RunPlan currentPlan() {
        return RunSessionStore.get().currentPlan();
    }

    /** Target sudah lolos validasi. Rute dibuat dari posisi terakhir pengguna. */
    public void generate(double distM, int timeS) {
        if (Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        if (!hasLocationPermission()) {
            error.setValue(new Event<>(R.string.picker_need_location));
            return;
        }
        if (lastLocation == null) {
            error.setValue(new Event<>(R.string.picker_waiting_location));
            return;
        }
        GeoPoint start = new GeoPoint(lastLocation.getLatitude(), lastLocation.getLongitude());
        loading.setValue(true);
        call = RouteRepository.generateLoop(start, distM, RouteRepository.randomSeed(), result -> {
            call = null;
            loading.setValue(false);
            if (result.isOk()) {
                RunSessionStore.get().setPlan(RunPlan.forRoute(result.route, distM, timeS));
                done.setValue(new Event<>(true));
            } else {
                error.setValue(new Event<>(RouteErrors.message(result.error)));
            }
        });
    }

    @Override
    protected void onCleared() {
        if (call != null) {
            call.cancel();
        }
        if (aiCall != null) {
            aiCall.cancel();
        }
        super.onCleared();
    }
}
