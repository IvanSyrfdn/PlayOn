package com.example.playon.ui;

import androidx.annotation.IdRes;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

/**
 * Navigasi antar layar. Diimplementasikan oleh MainActivity, dipanggil dari Fragment
 * lewat {@link #of(Fragment)}.
 */
public interface Navigator {

    /** Ganti layar penuh tanpa tab dan tanpa back stack (Persetujuan, izin, Login awal). */
    void showRoot(Fragment fragment);

    /** Persetujuan dan izin selesai. */
    void onConsentFinished();

    /** Buka layar tambahan di atas tab, bisa ditutup dengan tombol back. */
    void push(Fragment fragment);

    /** Tutup layar tambahan paling atas. */
    void back();

    /** Pindah tab. Aturan mode tamu tetap berlaku. */
    void selectTab(@IdRes int tabId);

    /** Keluar dari layar Record ke tab sebelumnya. */
    void closeRecord();

    /**
     * Buka Summary satu lari.
     *
     * @param afterRun true tepat setelah lari selesai: menutup Summary juga menutup Record
     */
    void openSummary(long runId, boolean afterRun);

    /** Buka halaman Login dari mode tamu. */
    void openLogin();

    /** Popup "Masuk dulu" untuk fitur yang butuh akun. */
    void requireLogin(@StringRes int messageRes);

    void continueAsGuest();

    void onLoggedIn();

    void onLoggedOut();

    static Navigator of(Fragment fragment) {
        return (Navigator) fragment.requireActivity();
    }
}
