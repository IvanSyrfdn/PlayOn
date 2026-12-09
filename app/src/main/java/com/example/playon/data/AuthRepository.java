package com.example.playon.data;

import android.graphics.Bitmap;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.playon.db.UserEntity;

/**
 * Akun pengguna. Layar lain hanya bergantung pada interface ini, jadi login Google
 * bisa ditambahkan nanti sebagai implementasi lain tanpa mengubah layar.
 */
public interface AuthRepository {

    /** @param photo foto profil yang sudah diperkecil, null kalau tanpa foto */
    void register(String name, String username, String password, @Nullable Bitmap photo,
                  Callback<AuthResult> callback);

    void login(String username, String password, Callback<AuthResult> callback);

    /** Hanya menghapus sesi. Data lari tetap di HP. */
    void logout();

    boolean isLoggedIn();

    long currentUserId();

    /** User yang sedang login; berisi null kalau tidak ada. */
    LiveData<UserEntity> currentUser();

    void updatePhoto(Bitmap photo, Callback<AuthResult> callback);
}
