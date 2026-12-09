package com.example.playon.ui.common;

import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.playon.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

/** Dialog "Simpan rute" dengan kolom nama yang sudah terisi saran nama. */
public final class RouteNameDialog {

    public static final int MAX_NAME_LENGTH = 40;

    public interface OnName {
        void onName(String name);
    }

    private RouteNameDialog() {
    }

    public static void show(Fragment fragment, String suggestion, OnName onName) {
        View content = LayoutInflater.from(fragment.requireContext())
                .inflate(R.layout.dialog_route_name, null, false);
        TextInputLayout field = content.findViewById(R.id.route_name_field);
        EditText input = content.findViewById(R.id.route_name_input);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        String start = suggestion == null ? "" : suggestion;
        if (start.length() > MAX_NAME_LENGTH) {
            start = start.substring(0, MAX_NAME_LENGTH);
        }
        input.setText(start);
        input.setSelection(start.length());

        AlertDialog dialog = new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle(R.string.maps_name_title)
                .setView(content)
                .setPositiveButton(R.string.maps_save, null)
                .setNegativeButton(R.string.action_cancel, null)
                .create();
        dialog.setOnShowListener(d -> {
            input.requestFocus();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) {
                    field.setError(fragment.getString(R.string.maps_name_required));
                    return;
                }
                onName.onName(name);
                dialog.dismiss();
            });
        });
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        input.setOnFocusChangeListener((v, f) -> field.setError(null));
        dialog.show();
    }
}
