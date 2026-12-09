package com.example.playon.ui.auth;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.playon.R;
import com.example.playon.data.AuthResult;
import com.example.playon.ui.Navigator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Halaman Login: username, password, link ke Daftar, dan "Lanjut tanpa akun". */
public class LoginFragment extends Fragment {

    private static final String ARG_ROOT = "root";

    private AuthViewModel vm;
    private TextInputLayout usernameLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText username;
    private TextInputEditText password;
    private MaterialButton submit;

    /** @param asRoot true kalau dibuka saat app dimulai (ada tombol tamu, tanpa tombol kembali) */
    public static LoginFragment newInstance(boolean asRoot) {
        LoginFragment f = new LoginFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_ROOT, asRoot);
        f.setArguments(args);
        return f;
    }

    private boolean isRoot() {
        return getArguments() == null || getArguments().getBoolean(ARG_ROOT, true);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_login, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        vm = new ViewModelProvider(this).get(AuthViewModel.class);
        usernameLayout = view.findViewById(R.id.login_username_layout);
        passwordLayout = view.findViewById(R.id.login_password_layout);
        username = view.findViewById(R.id.login_username);
        password = view.findViewById(R.id.login_password);
        submit = view.findViewById(R.id.login_submit);

        View back = view.findViewById(R.id.login_back);
        View guest = view.findViewById(R.id.login_guest);
        back.setVisibility(isRoot() ? View.GONE : View.VISIBLE);
        view.findViewById(R.id.login_guest_group)
                .setVisibility(isRoot() ? View.VISIBLE : View.GONE);
        back.setOnClickListener(v -> Navigator.of(this).back());
        guest.setOnClickListener(v -> Navigator.of(this).continueAsGuest());
        // Ref2: tab Daftar membuka layar Daftar; tab Masuk tetap terpilih di layar ini.
        MaterialButtonToggleGroup tabs = view.findViewById(R.id.auth_tabs);
        tabs.check(R.id.auth_tab_sign_in);
        tabs.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked && id == R.id.auth_tab_register) {
                group.check(R.id.auth_tab_sign_in);
                Navigator.of(this).push(new RegisterFragment());
            }
        });

        clearErrorOnType(username, usernameLayout);
        clearErrorOnType(password, passwordLayout);
        password.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        submit.setOnClickListener(v -> submit());

        vm.loading().observe(getViewLifecycleOwner(), loading -> {
            submit.setEnabled(!loading);
            submit.setText(loading ? R.string.auth_loading : R.string.action_sign_in);
        });
        vm.result().observe(getViewLifecycleOwner(), event -> {
            AuthResult r = event.consume();
            if (r == null) {
                return;
            }
            if (r.success) {
                Navigator.of(this).onLoggedIn();
            } else {
                passwordLayout.setError(r.message);
            }
        });
    }

    private void submit() {
        String u = text(username);
        String p = text(password);
        boolean ok = true;
        if (u.trim().isEmpty()) {
            usernameLayout.setError(getString(R.string.field_username_required));
            ok = false;
        }
        if (p.isEmpty()) {
            passwordLayout.setError(getString(R.string.field_password_required));
            ok = false;
        }
        if (ok) {
            vm.login(u, p);
        }
    }

    static String text(TextInputEditText field) {
        return field.getText() == null ? "" : field.getText().toString();
    }

    /** Error langsung hilang begitu pengguna mengetik lagi. */
    static void clearErrorOnType(TextInputEditText field, TextInputLayout layout) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                layout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }
}
