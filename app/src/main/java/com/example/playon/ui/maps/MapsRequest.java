package com.example.playon.ui.maps;

import androidx.annotation.Nullable;

import com.example.playon.model.Route;

/**
 * Titipan dari layar lain untuk tab Maps (misalnya saran rute di Beranda): rute yang harus
 * ditampilkan menyala, atau target jarak untuk rute loop baru. Diambil sekali saat tab Maps
 * terlihat.
 */
public final class MapsRequest {

    @Nullable private static Route route;
    private static int kind;
    private static double targetDistM;

    private MapsRequest() {
    }

    /** Tampilkan rute yang sudah ada. {@code kind} dari RouteBrowserViewModel.KIND_*. */
    public static synchronized void showRoute(Route r, int routeKind, double distM) {
        route = r;
        kind = routeKind;
        targetDistM = distM;
    }

    /** Buat rute loop baru sepanjang {@code distM} dari posisi pengguna. */
    public static synchronized void generate(double distM) {
        route = null;
        kind = RouteBrowserViewModel.KIND_NEW;
        targetDistM = distM;
    }

    /** Jalankan titipan (kalau ada) lalu kosongkan. */
    static synchronized void consume(Handler handler) {
        if (targetDistM <= 0) {
            return;
        }
        Route r = route;
        int k = kind;
        double d = targetDistM;
        route = null;
        targetDistM = 0;
        handler.handle(r, k, d);
    }

    interface Handler {
        void handle(@Nullable Route route, int kind, double targetDistM);
    }
}
