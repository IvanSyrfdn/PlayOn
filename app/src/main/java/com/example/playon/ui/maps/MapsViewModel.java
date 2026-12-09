package com.example.playon.ui.maps;

import android.app.Application;
import android.location.Location;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.playon.data.AppPrefs;
import com.example.playon.data.LocationRepository;
import com.example.playon.sensor.CompassLiveData;

/** State tab Maps: lokasi, arah hadap, jenis peta, dan mode ikuti. */
public class MapsViewModel extends AndroidViewModel {

    private final LocationRepository locationRepo;
    private final CompassLiveData compass;
    private final AppPrefs prefs;
    private boolean follow = true;

    public MapsViewModel(@NonNull Application app) {
        super(app);
        locationRepo = new LocationRepository(app);
        compass = new CompassLiveData(app);
        prefs = new AppPrefs(app);
    }

    public LiveData<Location> location() {
        return locationRepo.location();
    }

    public CompassLiveData heading() {
        return compass;
    }

    public boolean hasLocationPermission() {
        return locationRepo.hasPermission();
    }

    public boolean isLocationEnabled() {
        return locationRepo.isLocationEnabled();
    }

    public LiveData<Boolean> locationEnabled() {
        return locationRepo.locationEnabled();
    }

    public void onLocationPermissionGranted() {
        locationRepo.restart();
    }

    public int mapType() {
        return prefs.getMapType();
    }

    public int toggleMapType() {
        int next = prefs.getMapType() == 0 ? 1 : 0;
        prefs.setMapType(next);
        return next;
    }

    public boolean isFollowing() {
        return follow;
    }

    public void setFollowing(boolean follow) {
        this.follow = follow;
    }
}
