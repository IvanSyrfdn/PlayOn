package com.example.playon;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.example.playon.data.AppPrefs;
import com.example.playon.data.SessionStore;
import com.example.playon.service.RunSessionStore;
import com.example.playon.ui.Navigator;
import com.example.playon.ui.RunRecovery;
import com.example.playon.ui.auth.LoginFragment;
import com.example.playon.ui.consent.ConsentFragment;
import com.example.playon.ui.home.HomeFragment;
import com.example.playon.ui.maps.MapsFragment;
import com.example.playon.ui.profile.ProfileFragment;
import com.example.playon.ui.record.RecordFragment;
import com.example.playon.ui.summary.SummaryFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.maplibre.android.MapLibre;

/**
 * Satu-satunya Activity. Mengatur dua lapis Fragment:
 * <ul>
 *   <li>tab_container: 4 tab utama, disembunyikan/ditampilkan supaya state tiap tab tetap hidup;</li>
 *   <li>overlay_container: layar penuh di atas tab (Persetujuan, Login, Summary, dst.).</li>
 * </ul>
 */
public class MainActivity extends AppCompatActivity implements Navigator {

    /** Dari notifikasi lari: buka tab Record. */
    public static final String ACTION_OPEN_RECORD = "com.example.playon.OPEN_RECORD";

    private static final String TAG_ROOT = "root";
    private static final String KEY_STAGE = "stage";
    private static final String KEY_TAB = "tab";
    private static final String KEY_PREV_TAB = "prev_tab";

    /** Belum masuk ke tab: layar Persetujuan, izin, atau Login awal. */
    private static final int STAGE_ONBOARDING = 0;
    /** Sudah di tab utama, sebagai user login atau tamu. */
    private static final int STAGE_MAIN = 1;

    private static final int[] TAB_IDS = {
            R.id.tab_home, R.id.tab_maps, R.id.tab_record, R.id.tab_profile};

    private FragmentManager fm;
    private BottomNavigationView bottomNav;
    private View bottomBar;
    private View navIndicator;
    private AppPrefs appPrefs;
    private SessionStore session;

    private int stage = STAGE_ONBOARDING;
    private int currentTab = R.id.tab_home;
    private int previousTab = R.id.tab_home;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        // Harus sebelum MapView dibuat (layout di-inflate). Tanpa API key: tile dari OpenFreeMap
        // dan Esri tidak memerlukannya.
        MapLibre.getInstance(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        fm = getSupportFragmentManager();
        appPrefs = new AppPrefs(this);
        session = new SessionStore(this);
        bottomNav = findViewById(R.id.bottom_nav);
        bottomBar = findViewById(R.id.bottom_bar);
        navIndicator = findViewById(R.id.bottom_nav_indicator);
        // Posisi garis aktif dihitung ulang setiap lebar bottom bar berubah.
        bottomNav.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) {
                moveIndicator(currentTab, false);
            }
        });

        bottomNav.setOnItemSelectedListener(item -> requestTab(item.getItemId()));
        bottomNav.setOnItemReselectedListener(item -> { });
        fm.addOnBackStackChangedListener(this::updateChrome);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                onBack();
            }
        });

        if (savedInstanceState == null) {
            startFlow();
        } else {
            stage = savedInstanceState.getInt(KEY_STAGE, STAGE_ONBOARDING);
            currentTab = savedInstanceState.getInt(KEY_TAB, R.id.tab_home);
            previousTab = savedInstanceState.getInt(KEY_PREV_TAB, R.id.tab_home);
            checkMenu(currentTab);
            updateChrome();
        }
        showRecordIfRunning();
        // Selama lari, layar Record boleh tampil di atas lock screen (plan master bagian 1).
        RunSessionStore.get().status().observe(this, s -> setShowWhenLocked(
                s == RunSessionStore.Status.RUNNING || s == RunSessionStore.Status.PAUSED));
        if (savedInstanceState == null && stage == STAGE_MAIN && session.isLoggedIn()) {
            RunRecovery.check(this, this);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (ACTION_OPEN_RECORD.equals(intent.getAction())) {
            showRecordIfRunning();
        }
    }

    /** Selama ada lari yang berjalan, app selalu dibuka di layar Record. */
    private void showRecordIfRunning() {
        if (stage != STAGE_MAIN || !RunSessionStore.get().isActive() || !session.isLoggedIn()) {
            return;
        }
        // Tutup layar tambahan (misalnya Setting) supaya Record terlihat.
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        if (currentTab != R.id.tab_record) {
            selectTab(R.id.tab_record);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_STAGE, stage);
        outState.putInt(KEY_TAB, currentTab);
        outState.putInt(KEY_PREV_TAB, previousTab);
    }

    // ------------------------------------------------------------------ alur awal

    private void startFlow() {
        if (!appPrefs.isConsentGiven()) {
            showRoot(new ConsentFragment());
        } else if (!session.isLoggedIn()) {
            showRoot(LoginFragment.newInstance(true));
        } else {
            enterMain();
        }
    }

    @Override
    public void showRoot(Fragment fragment) {
        stage = STAGE_ONBOARDING;
        fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        removeTabs(tx);
        tx.replace(R.id.overlay_container, fragment, TAG_ROOT);
        tx.commit();
        updateChrome();
    }

    @Override
    public void onConsentFinished() {
        if (session.isLoggedIn()) {
            enterMain();
        } else {
            showRoot(LoginFragment.newInstance(true));
        }
    }

    /** Masuk ke tab utama dari awal (tab lama dibuang supaya data user sebelumnya tidak terbawa). */
    private void enterMain() {
        stage = STAGE_MAIN;
        fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        removeTabs(tx);
        Fragment root = fm.findFragmentByTag(TAG_ROOT);
        if (root != null) {
            tx.remove(root);
        }
        tx.add(R.id.tab_container, createTab(R.id.tab_home), tabTag(R.id.tab_home));
        tx.commit();
        currentTab = R.id.tab_home;
        previousTab = R.id.tab_home;
        checkMenu(currentTab);
        updateChrome();
    }

    // ------------------------------------------------------------------ akun

    @Override
    public void continueAsGuest() {
        enterMain();
    }

    @Override
    public void onLoggedIn() {
        enterMain();
        RunRecovery.check(this, this);
    }

    @Override
    public void onLoggedOut() {
        showRoot(LoginFragment.newInstance(true));
    }

    @Override
    public void openLogin() {
        push(LoginFragment.newInstance(false));
    }

    @Override
    public void requireLogin(@StringRes int messageRes) {
        android.view.View content = getLayoutInflater().inflate(R.layout.dialog_guest_login, null);
        ((android.widget.TextView) content.findViewById(R.id.guest_message)).setText(messageRes);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(content)
                .create();
        content.findViewById(R.id.guest_sign_in).setOnClickListener(v -> {
            dialog.dismiss();
            openLogin();
        });
        content.findViewById(R.id.guest_later).setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    // ------------------------------------------------------------------ tab

    @Override
    public void selectTab(@IdRes int tabId) {
        if (requestTab(tabId)) {
            checkMenu(tabId);
        }
    }

    @Override
    public void closeRecord() {
        selectTab(previousTab == R.id.tab_record ? R.id.tab_home : previousTab);
    }

    /** @return true kalau tab boleh dibuka; false kalau dicegat aturan mode tamu */
    private boolean requestTab(@IdRes int tabId) {
        boolean loggedIn = session.isLoggedIn();
        if (tabId == R.id.tab_record && !loggedIn) {
            requireLogin(R.string.guest_prompt_record);
            return false;
        }
        if (tabId == R.id.tab_profile && !loggedIn) {
            openLogin();
            return false;
        }
        showTab(tabId);
        return true;
    }

    private void showTab(@IdRes int tabId) {
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        for (int id : TAB_IDS) {
            Fragment f = fm.findFragmentByTag(tabTag(id));
            if (f != null && id != tabId) {
                tx.hide(f);
            }
        }
        Fragment target = fm.findFragmentByTag(tabTag(tabId));
        if (target == null) {
            tx.add(R.id.tab_container, createTab(tabId), tabTag(tabId));
        } else {
            tx.show(target);
        }
        tx.commit();

        if (tabId == R.id.tab_record && currentTab != R.id.tab_record) {
            previousTab = currentTab;
        }
        currentTab = tabId;
        moveIndicator(tabId, true);
        updateChrome();
    }

    private void removeTabs(FragmentTransaction tx) {
        for (int id : TAB_IDS) {
            Fragment f = fm.findFragmentByTag(tabTag(id));
            if (f != null) {
                tx.remove(f);
            }
        }
    }

    private static Fragment createTab(@IdRes int tabId) {
        if (tabId == R.id.tab_maps) {
            return new MapsFragment();
        } else if (tabId == R.id.tab_record) {
            return new RecordFragment();
        } else if (tabId == R.id.tab_profile) {
            return new ProfileFragment();
        }
        return new HomeFragment();
    }

    private static String tabTag(@IdRes int tabId) {
        return "tab_" + tabId;
    }

    /** Tandai item bottom bar tanpa memicu listener. */
    private void checkMenu(@IdRes int tabId) {
        bottomNav.getMenu().findItem(tabId).setChecked(true);
        moveIndicator(tabId, false);
    }

    /** Geser garis magenta ke atas item tab yang aktif. */
    private void moveIndicator(@IdRes int tabId, boolean animate) {
        int index = 0;
        for (int i = 0; i < TAB_IDS.length; i++) {
            if (TAB_IDS[i] == tabId) {
                index = i;
            }
        }
        int width = bottomNav.getWidth();
        if (width == 0) {
            // Belum di-layout: hitung ulang lewat OnLayoutChangeListener.
            return;
        }
        float itemWidth = width / (float) TAB_IDS.length;
        int indicatorWidth = getResources().getDimensionPixelSize(R.dimen.nav_indicator_width);
        float x = itemWidth * index + (itemWidth - indicatorWidth) / 2f;
        navIndicator.setVisibility(View.VISIBLE);
        if (animate) {
            navIndicator.animate().translationX(x)
                    .setDuration(getResources().getInteger(android.R.integer.config_shortAnimTime))
                    .start();
        } else {
            navIndicator.animate().cancel();
            navIndicator.setTranslationX(x);
        }
    }

    // ------------------------------------------------------------------ layar tambahan

    @Override
    public void openSummary(long runId, boolean afterRun) {
        push(SummaryFragment.newInstance(runId, afterRun));
    }

    @Override
    public void push(Fragment fragment) {
        fm.beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out,
                        android.R.anim.fade_in, android.R.anim.fade_out)
                .add(R.id.overlay_container, fragment)
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void back() {
        getOnBackPressedDispatcher().onBackPressed();
    }

    private void onBack() {
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack();
        } else if (stage == STAGE_MAIN && currentTab == R.id.tab_record) {
            closeRecord();
        } else if (stage == STAGE_MAIN && currentTab != R.id.tab_home) {
            selectTab(R.id.tab_home);
        } else {
            finish();
        }
    }

    /** Bottom bar hanya tampil di tab utama, bukan di layar Record atau layar tambahan. */
    private void updateChrome() {
        boolean show = stage == STAGE_MAIN
                && fm.getBackStackEntryCount() == 0
                && currentTab != R.id.tab_record;
        int visibility = show ? View.VISIBLE : View.GONE;
        bottomBar.setVisibility(visibility);
    }
}
