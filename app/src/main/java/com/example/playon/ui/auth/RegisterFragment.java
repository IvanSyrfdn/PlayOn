package com.example.playon.ui.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.playon.R;
import com.example.playon.data.AuthResult;
import com.example.playon.domain.AccountValidator;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.common.AvatarView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Daftar akun lokal: nama, username, password, foto opsional dari galeri. */
public class RegisterFragment extends Fragment {

    private AuthViewModel vm;
    private TextInputLayout nameLayout;
    private TextInputLayout usernameLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText name;
    private TextInputEditText username;
    private TextInputEditText password;
    private MaterialButton submit;
    private AvatarView avatar;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    vm.pickPhoto(uri);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_register, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(AuthViewModel.class);
        nameLayout = view.findViewById(R.id.register_name_layout);
        usernameLayout = view.findViewById(R.id.register_username_layout);
        passwordLayout = view.findViewById(R.id.register_password_layout);
        name = view.findViewById(R.id.register_name);
        username = view.findViewById(R.id.register_username);
        password = view.findViewById(R.id.register_password);
        submit = view.findViewById(R.id.register_submit);
        avatar = view.findViewById(R.id.register_avatar);

        // Ref2: Daftar hanya dibuka dari Masuk, jadi tab Masuk cukup kembali.
        MaterialButtonToggleGroup tabs = view.findViewById(R.id.auth_tabs);
        tabs.check(R.id.auth_tab_register);
        tabs.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked && id == R.id.auth_tab_sign_in) {
                group.check(R.id.auth_tab_register);
                Navigator.of(this).back();
            }
        });
        view.findViewById(R.id.register_photo).setOnClickListener(v -> pickPhoto.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        LoginFragment.clearErrorOnType(name, nameLayout);
        LoginFragment.clearErrorOnType(username, usernameLayout);
        LoginFragment.clearErrorOnType(password, passwordLayout);
        // Validasi saat field ditinggalkan, bukan setiap ketikan.
        name.setOnFocusChangeListener((v, has) -> {
            if (!has && !LoginFragment.text(name).isEmpty()) {
                nameLayout.setError(AccountValidator.validateName(LoginFragment.text(name)));
            }
        });
        username.setOnFocusChangeListener((v, has) -> {
            if (!has && !LoginFragment.text(username).isEmpty()) {
                usernameLayout.setError(
                        AccountValidator.validateUsername(LoginFragment.text(username)));
            }
        });
        password.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        submit.setOnClickListener(v -> submit());

        vm.photo().observe(getViewLifecycleOwner(), bmp -> {
            if (bmp != null) {
                avatar.setPhoto(bmp);
            }
        });
        vm.photoFailed().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                Toast.makeText(requireContext(), R.string.photo_failed, Toast.LENGTH_SHORT).show();
            }
        });
        vm.loading().observe(getViewLifecycleOwner(), loading -> {
            submit.setEnabled(!loading);
            submit.setText(loading ? R.string.auth_loading : R.string.register_submit);
        });
        vm.result().observe(getViewLifecycleOwner(), event -> {
            AuthResult r = event.consume();
            if (r == null) {
                return;
            }
            if (r.success) {
                Navigator.of(this).onLoggedIn();
                return;
            }
            if (r.field == AuthResult.FIELD_NAME) {
                nameLayout.setError(r.message);
            } else if (r.field == AuthResult.FIELD_USERNAME) {
                usernameLayout.setError(r.message);
            } else {
                passwordLayout.setError(r.message);
            }
        });
    }

    private void submit() {
        String n = LoginFragment.text(name);
        String u = LoginFragment.text(username);
        String p = LoginFragment.text(password);
        String nameError = AccountValidator.validateName(n);
        String userError = AccountValidator.validateUsername(u);
        String passError = AccountValidator.validatePassword(p);
        nameLayout.setError(nameError);
        usernameLayout.setError(userError);
        passwordLayout.setError(passError);
        if (nameError == null && userError == null && passError == null) {
            vm.register(n, u, p);
        }
    }
}
