package com.example.playon.ui.auth;

import android.app.Application;
import android.graphics.Bitmap;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.data.AppExecutors;
import com.example.playon.data.AuthRepository;
import com.example.playon.data.AuthResult;
import com.example.playon.data.LocalAuthRepository;
import com.example.playon.data.PhotoStore;
import com.example.playon.ui.common.Event;

/** State layar Login dan Daftar. */
public class AuthViewModel extends AndroidViewModel {

    private final AuthRepository auth;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<AuthResult>> result = new MutableLiveData<>();
    private final MutableLiveData<Bitmap> photo = new MutableLiveData<>();
    private final MutableLiveData<Event<Boolean>> photoFailed = new MutableLiveData<>();

    public AuthViewModel(@NonNull Application app) {
        super(app);
        auth = new LocalAuthRepository(app);
    }

    public LiveData<Boolean> loading() {
        return loading;
    }

    public LiveData<Event<AuthResult>> result() {
        return result;
    }

    public LiveData<Bitmap> photo() {
        return photo;
    }

    public LiveData<Event<Boolean>> photoFailed() {
        return photoFailed;
    }

    public void login(String username, String password) {
        if (Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        loading.setValue(true);
        auth.login(username, password, r -> {
            loading.setValue(false);
            result.setValue(new Event<>(r));
        });
    }

    public void register(String name, String username, String password) {
        if (Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        loading.setValue(true);
        auth.register(name, username, password, photo.getValue(), r -> {
            loading.setValue(false);
            result.setValue(new Event<>(r));
        });
    }

    /** Foto dari galeri diperkecil di background, lalu dipakai sebagai pratinjau. */
    public void pickPhoto(Uri uri) {
        Application app = getApplication();
        AppExecutors.work(() -> {
            Bitmap bmp = PhotoStore.loadScaled(app, uri, PhotoStore.MAX_PX);
            if (bmp != null) {
                photo.postValue(bmp);
            } else {
                photoFailed.postValue(new Event<>(true));
            }
        });
    }
}
