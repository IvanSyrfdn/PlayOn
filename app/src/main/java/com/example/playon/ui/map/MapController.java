package com.example.playon.ui.map;

import android.content.Context;
import android.location.Location;
import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.playon.R;
import com.example.playon.model.GeoPoint;

import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdate;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.location.LocationComponent;
import org.maplibre.android.location.LocationComponentActivationOptions;
import org.maplibre.android.location.LocationComponentOptions;
import org.maplibre.android.location.modes.CameraMode;
import org.maplibre.android.location.modes.RenderMode;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.maps.UiSettings;
import org.maplibre.android.style.layers.FillExtrusionLayer;
import org.maplibre.android.style.layers.Layer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Satu pintu ke peta MapLibre untuk tab Maps, Record, dan Summary: jenis peta, atribusi,
 * avatar pengguna dengan kerucut kompas, rute menyala, jejak lari, dan kamera.
 *
 * <p>Semua method boleh dipanggil sebelum peta siap. Nilainya disimpan lalu diterapkan saat
 * style selesai dimuat, termasuk setiap kali jenis peta diganti (ganti style menghapus semua
 * lapisan tambahan).</p>
 *
 * <p>Pemilik wajib meneruskan siklus hidup: {@link #onStart()}, {@link #onResume()},
 * {@link #onPause()}, {@link #onStop()}, {@link #onDestroy()}, {@link #onLowMemory()}, dan
 * {@link #onSaveInstanceState(Bundle)}.</p>
 */
public class MapController {

    /** Tampilan awal sebelum lokasi diketahui: seluruh Indonesia. */
    public static final GeoPoint DEFAULT_CENTER = new GeoPoint(-2.5, 118.0);
    public static final double DEFAULT_ZOOM = 3.6;
    /** Zoom saat kamera mengikuti pengguna. */
    public static final double FOLLOW_ZOOM = 16.0;
    private static final double MIN_ZOOM = 3.0;
    private static final int CAMERA_MS = 600;

    private static final String SRC_ROUTE = "playon-route";
    private static final String SRC_TRACK = "playon-track";
    private static final String LAYER_ROUTE_GLOW = "playon-route-glow";
    private static final String LAYER_ROUTE = "playon-route-line";
    private static final String LAYER_TRACK = "playon-track-line";

    /** Dipanggil saat pengguna menggeser peta dengan jari (untuk mematikan mode ikuti). */
    public interface OnUserMoveListener {
        void onUserMove();
    }

    private final Context context;
    private final MapView view;
    private final TextView attribution;
    private final AppCompassEngine compass = new AppCompassEngine();
    private final float density;

    @Nullable private MapLibreMap map;
    @Nullable private Style style;
    @Nullable private LocationComponent puck;
    @Nullable private OnUserMoveListener userMoveListener;
    @Nullable private Runnable loadFailedListener;

    private int type;
    private List<GeoPoint> route = Collections.emptyList();
    private List<GeoPoint> track = Collections.emptyList();
    @Nullable private Location lastLocation;
    private boolean hasHeading;
    @Nullable private CameraUpdate pendingCamera;
    private boolean loadFailed;
    private boolean gesturesEnabled = true;

    public MapController(@NonNull Context context, @NonNull MapView view,
                         @NonNull TextView attribution, int type,
                         @Nullable Bundle savedInstanceState) {
        this.context = context;
        this.view = view;
        this.attribution = attribution;
        this.type = type;
        this.density = context.getResources().getDisplayMetrics().density;
        attribution.setText(MapStyles.attribution(type));

        view.onCreate(savedInstanceState);
        view.addOnDidFailLoadingMapListener(message -> {
            loadFailed = true;
            if (loadFailedListener != null) {
                loadFailedListener.run();
            }
        });
        view.getMapAsync(this::onMapReady);
    }

    // ------------------------------------------------------------------ setup

    private void onMapReady(@NonNull MapLibreMap m) {
        map = m;
        UiSettings ui = m.getUiSettings();
        // Atribusi dan logo ditampilkan sendiri lewat TextView, supaya teksnya selalu terlihat.
        ui.setAttributionEnabled(false);
        ui.setLogoEnabled(false);
        ui.setCompassEnabled(false);
        // Peta selalu menghadap utara, sama seperti sebelumnya. Arah hadap ditunjukkan kerucut avatar.
        ui.setRotateGesturesEnabled(false);
        ui.setTiltGesturesEnabled(false);
        if (!gesturesEnabled) {
            ui.setAllGesturesEnabled(false);
        }
        m.setMinZoomPreference(MIN_ZOOM);

        m.addOnCameraMoveStartedListener(reason -> {
            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE
                    && userMoveListener != null) {
                userMoveListener.onUserMove();
            }
        });

        if (pendingCamera != null) {
            m.moveCamera(pendingCamera);
            pendingCamera = null;
        } else {
            m.setCameraPosition(new CameraPosition.Builder()
                    .target(toLatLng(DEFAULT_CENTER)).zoom(DEFAULT_ZOOM).build());
        }
        loadStyle();
    }

    private void loadStyle() {
        if (map == null) {
            return;
        }
        style = null;
        loadFailed = false;
        map.setMaxZoomPreference(MapStyles.maxZoom(type));
        map.setStyle(MapStyles.builder(type), this::onStyleLoaded);
    }

    private void onStyleLoaded(@NonNull Style s) {
        style = s;
        addTrackAndRouteLayers(s);
        pushLine(SRC_ROUTE, route);
        pushLine(SRC_TRACK, track);
        if (puck == null) {
            activatePuck(s);
        }
        if (lastLocation != null) {
            setUserLocation(lastLocation);
        }
    }

    /** Rute: garis lebar transparan (glow) di bawah garis tipis terang. Jejak lari di atasnya. */
    private void addTrackAndRouteLayers(Style s) {
        s.addSource(new GeoJsonSource(SRC_ROUTE));
        s.addSource(new GeoJsonSource(SRC_TRACK));

        LineLayer glow = new LineLayer(LAYER_ROUTE_GLOW, SRC_ROUTE).withProperties(
                PropertyFactory.lineColor(color(R.color.map_route_glow)),
                PropertyFactory.lineWidth(dp(R.dimen.map_route_glow_width)),
                PropertyFactory.lineBlur(dp(R.dimen.map_route_glow_blur)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND));
        LineLayer line = new LineLayer(LAYER_ROUTE, SRC_ROUTE).withProperties(
                PropertyFactory.lineColor(color(R.color.map_route)),
                PropertyFactory.lineWidth(dp(R.dimen.map_route_width)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND));
        LineLayer trackLine = new LineLayer(LAYER_TRACK, SRC_TRACK).withProperties(
                PropertyFactory.lineColor(color(R.color.map_track)),
                PropertyFactory.lineWidth(dp(R.dimen.map_track_width)),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND));

        // Di bawah label jalan supaya nama jalan tetap terbaca, dan selalu di bawah avatar.
        String below = firstSymbolLayerId(s);
        for (Layer layer : new Layer[]{glow, line, trackLine}) {
            if (below != null) {
                s.addLayerBelow(layer, below);
            } else {
                s.addLayer(layer);
            }
        }
    }

    /**
     * Layer label pertama yang ada di atas semua bangunan 3D. Kalau rute disisipkan di bawah
     * label yang lebih awal, bangunan 3D (fill-extrusion) di style Liberty menutupi garisnya.
     */
    @Nullable
    private static String firstSymbolLayerId(Style s) {
        java.util.List<Layer> layers = s.getLayers();
        int start = 0;
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i) instanceof FillExtrusionLayer) {
                start = i + 1;
            }
        }
        for (int i = start; i < layers.size(); i++) {
            Layer layer = layers.get(i);
            if (layer instanceof SymbolLayer || layer.getId().startsWith("mapbox-location")) {
                return layer.getId();
            }
        }
        return null;
    }

    /** Avatar: titik navy bercincin putih, lingkaran akurasi, dan kerucut arah dari kompas app. */
    @SuppressWarnings("MissingPermission")
    private void activatePuck(Style s) {
        if (map == null) {
            return;
        }
        LocationComponentOptions options = LocationComponentOptions.builder(context)
                .foregroundTintColor(color(R.color.map_avatar))
                .backgroundTintColor(color(R.color.map_avatar_ring))
                .bearingDrawable(R.drawable.map_heading_cone)
                .accuracyColor(color(R.color.map_avatar))
                .accuracyAlpha(0.12f)
                .enableStaleState(false)
                .elevation(0f)
                .build();
        LocationComponent lc = map.getLocationComponent();
        // Posisi dikirim sendiri dari LocationRepository / service, bukan dari engine MapLibre.
        lc.activateLocationComponent(LocationComponentActivationOptions.builder(context, s)
                .locationComponentOptions(options)
                .useDefaultLocationEngine(false)
                .build());
        lc.setCompassEngine(compass);
        lc.setCameraMode(CameraMode.NONE);
        lc.setRenderMode(hasHeading ? RenderMode.COMPASS : RenderMode.NORMAL);
        puck = lc;
    }

    // ------------------------------------------------------------------ API

    /**
     * Matikan geser dan zoom dengan jari, misalnya untuk peta kecil di dalam layar yang bisa
     * di-scroll (Summary). Panggil sebelum peta siap atau kapan saja.
     */
    public void setGesturesEnabled(boolean enabled) {
        gesturesEnabled = enabled;
        if (map != null) {
            UiSettings ui = map.getUiSettings();
            ui.setScrollGesturesEnabled(enabled);
            ui.setZoomGesturesEnabled(enabled);
            ui.setDoubleTapGesturesEnabled(enabled);
            ui.setQuickZoomGesturesEnabled(enabled);
        }
    }

    public void setOnUserMoveListener(@Nullable OnUserMoveListener listener) {
        userMoveListener = listener;
    }

    /** Dipanggil kalau style gagal dimuat, misalnya tanpa internet dan belum ada cache. */
    public void setOnLoadFailedListener(@Nullable Runnable listener) {
        loadFailedListener = listener;
    }

    public int getType() {
        return type;
    }

    /** Ganti jenis peta (standar/satelit) beserta atribusinya. */
    public void setType(int newType) {
        if (newType == type && (style != null || map == null)) {
            return;
        }
        type = newType;
        attribution.setText(MapStyles.attribution(type));
        loadStyle();
    }

    /** True kalau style terakhir gagal dimuat (biasanya karena tidak ada internet). */
    public boolean hasLoadFailed() {
        return loadFailed;
    }

    /** Coba muat ulang style, misalnya setelah internet kembali. */
    public void retryIfFailed() {
        if (loadFailed) {
            loadStyle();
        }
    }

    @SuppressWarnings("MissingPermission")
    public void setUserLocation(@NonNull Location location) {
        lastLocation = location;
        if (puck == null || style == null) {
            return;
        }
        if (!puck.isLocationComponentEnabled()) {
            puck.setLocationComponentEnabled(true);
            puck.setRenderMode(hasHeading ? RenderMode.COMPASS : RenderMode.NORMAL);
        }
        puck.forceLocationUpdate(location);
    }

    @Nullable
    public GeoPoint getUserPosition() {
        return lastLocation == null ? null
                : new GeoPoint(lastLocation.getLatitude(), lastLocation.getLongitude());
    }

    /** @param degrees arah hadap dari utara sejati, atau null untuk menyembunyikan kerucut */
    public void setHeading(@Nullable Float degrees) {
        boolean show = degrees != null;
        if (show != hasHeading) {
            hasHeading = show;
            if (puck != null && puck.isLocationComponentActivated()) {
                puck.setRenderMode(show ? RenderMode.COMPASS : RenderMode.NORMAL);
            }
        }
        if (degrees != null) {
            compass.update(degrees);
        }
    }

    /** Rute yang dipilih (tampil menyala). List kosong untuk menghapus. */
    public void setRoute(@Nullable List<GeoPoint> points) {
        route = points == null ? Collections.emptyList() : new ArrayList<>(points);
        pushLine(SRC_ROUTE, route);
    }

    /** Jejak lari yang sudah terekam. List kosong untuk menghapus. */
    public void setTrack(@Nullable List<GeoPoint> points) {
        track = points == null ? Collections.emptyList() : new ArrayList<>(points);
        pushLine(SRC_TRACK, track);
    }

    public double getZoom() {
        return map == null ? DEFAULT_ZOOM : map.getCameraPosition().zoom;
    }

    /** Pindahkan kamera ke titik. zoom &lt;= 0 berarti zoom tidak diubah. */
    public void moveTo(@NonNull GeoPoint p, double zoom, boolean animate) {
        CameraUpdate update = zoom > 0
                ? CameraUpdateFactory.newLatLngZoom(toLatLng(p), zoom)
                : CameraUpdateFactory.newLatLng(toLatLng(p));
        applyCamera(update, animate);
    }

    /** Tampilkan semua titik (rute atau jejak) dengan jarak tepi dalam piksel. */
    public void showAll(@NonNull List<GeoPoint> points, int paddingPx, boolean animate) {
        if (points.isEmpty()) {
            return;
        }
        if (points.size() == 1) {
            moveTo(points.get(0), FOLLOW_ZOOM, animate);
            return;
        }
        LatLngBounds.Builder b = new LatLngBounds.Builder();
        for (GeoPoint p : points) {
            b.include(toLatLng(p));
        }
        applyCamera(CameraUpdateFactory.newLatLngBounds(b.build(), paddingPx), animate);
    }

    /** Seperti {@link #showAll(List, int, boolean)}, dengan jarak tepi berbeda tiap sisi. */
    public void showAll(@NonNull List<GeoPoint> points, int left, int top, int right, int bottom,
                        boolean animate) {
        if (points.size() < 2) {
            showAll(points, 0, animate);
            return;
        }
        LatLngBounds.Builder b = new LatLngBounds.Builder();
        for (GeoPoint p : points) {
            b.include(toLatLng(p));
        }
        applyCamera(CameraUpdateFactory.newLatLngBounds(b.build(), left, top, right, bottom),
                animate);
    }

    private void applyCamera(CameraUpdate update, boolean animate) {
        if (map == null) {
            pendingCamera = update;
        } else if (animate) {
            map.animateCamera(update, CAMERA_MS);
        } else {
            map.moveCamera(update);
        }
    }

    // ------------------------------------------------------------------ siklus hidup

    public void onStart() {
        view.onStart();
    }

    public void onResume() {
        view.onResume();
    }

    public void onPause() {
        view.onPause();
    }

    public void onStop() {
        view.onStop();
    }

    public void onLowMemory() {
        view.onLowMemory();
    }

    public void onSaveInstanceState(@NonNull Bundle out) {
        view.onSaveInstanceState(out);
    }

    public void onDestroy() {
        userMoveListener = null;
        loadFailedListener = null;
        view.onDestroy();
        map = null;
        style = null;
        puck = null;
    }

    // ------------------------------------------------------------------ util

    private void pushLine(String sourceId, List<GeoPoint> points) {
        if (style == null) {
            return;
        }
        GeoJsonSource source = style.getSourceAs(sourceId);
        if (source == null) {
            return;
        }
        if (points.size() < 2) {
            source.setGeoJson(FeatureCollection.fromFeatures(new Feature[0]));
            return;
        }
        List<Point> line = new ArrayList<>(points.size());
        for (GeoPoint p : points) {
            line.add(Point.fromLngLat(p.getLongitude(), p.getLatitude()));
        }
        source.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(line)));
    }

    private static LatLng toLatLng(GeoPoint p) {
        return new LatLng(p.getLatitude(), p.getLongitude());
    }

    private int color(int res) {
        return ContextCompat.getColor(context, res);
    }

    /** Ukuran di style MapLibre memakai dp, jadi dimen (px) dibagi density. */
    private float dp(int dimenRes) {
        return context.getResources().getDimension(dimenRes) / density;
    }
}
