package com.example.playon.ui.common;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.example.playon.data.AuthRepository;
import com.example.playon.data.LocalAuthRepository;
import com.example.playon.db.UserEntity;

/** User yang sedang login, untuk avatar dan nama di Beranda dan Profil. */
public class CurrentUserViewModel extends AndroidViewModel {

    private final AuthRepository auth;
    private final LiveData<UserEntity> user;

    public CurrentUserViewModel(@NonNull Application app) {
        super(app);
        auth = new LocalAuthRepository(app);
        user = auth.currentUser();
    }

    public LiveData<UserEntity> user() {
        return user;
    }

    public AuthRepository auth() {
        return auth;
    }
}
