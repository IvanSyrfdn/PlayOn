package com.example.playon.data;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.graphics.Bitmap;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.playon.db.AppDatabase;
import com.example.playon.db.UserDao;
import com.example.playon.db.UserEntity;
import com.example.playon.domain.AccountValidator;
import com.example.playon.domain.PasswordHasher;

/** Akun lokal: username dan password, disimpan di Room. Tidak ada server. */
public class LocalAuthRepository implements AuthRepository {

    private static final String WRONG_LOGIN = "Username atau password salah.";

    private final Context appContext;
    private final UserDao userDao;
    private final SessionStore session;

    public LocalAuthRepository(Context context) {
        appContext = context.getApplicationContext();
        userDao = AppDatabase.get(appContext).users();
        session = new SessionStore(appContext);
    }

    @Override
    public void register(String name, String username, String password, @Nullable Bitmap photo,
                         Callback<AuthResult> callback) {
        AppExecutors.work(() -> {
            AuthResult result = doRegister(name, username, password, photo);
            AppExecutors.main(() -> callback.onResult(result));
        });
    }

    private AuthResult doRegister(String name, String username, String password,
                                  @Nullable Bitmap photo) {
        String error = AccountValidator.validateName(name);
        if (error != null) {
            return AuthResult.error(AuthResult.FIELD_NAME, error);
        }
        error = AccountValidator.validateUsername(username);
        if (error != null) {
            return AuthResult.error(AuthResult.FIELD_USERNAME, error);
        }
        error = AccountValidator.validatePassword(password);
        if (error != null) {
            return AuthResult.error(AuthResult.FIELD_PASSWORD, error);
        }

        UserEntity user = new UserEntity();
        user.name = name.trim();
        user.username = AccountValidator.normalizeUsername(username);
        user.salt = PasswordHasher.newSalt();
        user.passwordHash = PasswordHasher.hash(password, user.salt);
        user.createdTs = System.currentTimeMillis();
        try {
            user.id = userDao.insert(user);
        } catch (SQLiteConstraintException e) {
            return AuthResult.error(AuthResult.FIELD_USERNAME, "Username sudah dipakai.");
        }

        if (photo != null) {
            String path = PhotoStore.save(appContext, user.id, photo);
            if (path != null) {
                user.photoUri = path;
                userDao.update(user);
            }
        }
        session.setUserId(user.id);
        return AuthResult.ok(user.id);
    }

    @Override
    public void login(String username, String password, Callback<AuthResult> callback) {
        AppExecutors.work(() -> {
            AuthResult result;
            UserEntity user = userDao.findByUsername(AccountValidator.normalizeUsername(username));
            if (user != null && PasswordHasher.verify(password, user.salt, user.passwordHash)) {
                session.setUserId(user.id);
                result = AuthResult.ok(user.id);
            } else {
                result = AuthResult.error(AuthResult.FIELD_PASSWORD, WRONG_LOGIN);
            }
            AuthResult r = result;
            AppExecutors.main(() -> callback.onResult(r));
        });
    }

    @Override
    public void logout() {
        session.clear();
    }

    @Override
    public boolean isLoggedIn() {
        return session.isLoggedIn();
    }

    @Override
    public long currentUserId() {
        return session.getUserId();
    }

    @Override
    public LiveData<UserEntity> currentUser() {
        long id = session.getUserId();
        if (id == SessionStore.NO_USER) {
            return new MutableLiveData<>(null);
        }
        return userDao.observeById(id);
    }

    @Override
    public void updatePhoto(Bitmap photo, Callback<AuthResult> callback) {
        long id = session.getUserId();
        AppExecutors.work(() -> {
            AuthResult result;
            UserEntity user = id == SessionStore.NO_USER ? null : userDao.findById(id);
            String path = user == null ? null : PhotoStore.save(appContext, id, photo);
            if (path == null) {
                result = AuthResult.error(AuthResult.FIELD_NONE, "Foto gagal disimpan.");
            } else {
                String old = user.photoUri;
                user.photoUri = path;
                userDao.update(user);
                PhotoStore.delete(old);
                result = AuthResult.ok(id);
            }
            AuthResult r = result;
            AppExecutors.main(() -> callback.onResult(r));
        });
    }
}
