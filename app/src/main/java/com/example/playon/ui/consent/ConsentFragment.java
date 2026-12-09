package com.example.playon.ui.consent;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.playon.R;
import com.example.playon.data.AppPrefs;
import com.example.playon.ui.Navigator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;

/** Layar Persetujuan, muncul sekali saat pertama buka app. */
public class ConsentFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_consent, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        MaterialCheckBox check = view.findViewById(R.id.consent_check);
        MaterialButton next = view.findViewById(R.id.consent_continue);
        next.setEnabled(check.isChecked());
        check.setOnCheckedChangeListener((b, checked) -> next.setEnabled(checked));
        next.setOnClickListener(v -> {
            if (PermissionFragment.hasPendingSteps(requireContext())) {
                Navigator.of(this).showRoot(new PermissionFragment());
            } else {
                new AppPrefs(requireContext()).setConsentGiven(true);
                Navigator.of(this).onConsentFinished();
            }
        });
    }
}
