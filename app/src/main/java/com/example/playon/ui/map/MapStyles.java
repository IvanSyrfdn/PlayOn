package com.example.playon.ui.map;

import androidx.annotation.StringRes;

import com.example.playon.R;

import org.maplibre.android.maps.Style;

/**
 * Jenis peta. Keduanya gratis tanpa API key:
 * <ul>
 *   <li>Standar: OpenFreeMap style Liberty (tile vektor, tajam di zoom berapa pun);</li>
 *   <li>Satelit: Esri World Imagery (tile raster, sampai zoom 19).</li>
 * </ul>
 */
public final class MapStyles {

    public static final int STANDARD = 0;
    public static final int SATELLITE = 1;

    static final String OPENFREEMAP_LIBERTY = "https://tiles.openfreemap.org/styles/liberty";

    /** URL tile Esri berurutan {z}/{y}/{x}, berbeda dari pola XYZ biasa. */
    private static final String ESRI_IMAGERY =
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}";

    /** Style satelit ditulis sendiri: satu sumber raster Esri, plus glyph supaya label teks tetap bisa dipakai. */
    private static final String SATELLITE_JSON = "{"
            + "\"version\":8,"
            + "\"glyphs\":\"https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf\","
            + "\"sources\":{\"esri\":{\"type\":\"raster\",\"tiles\":[\"" + ESRI_IMAGERY + "\"],"
            + "\"tileSize\":256,\"maxzoom\":19}},"
            + "\"layers\":[{\"id\":\"esri\",\"type\":\"raster\",\"source\":\"esri\"}]"
            + "}";

    private MapStyles() {
    }

    static Style.Builder builder(int type) {
        return type == SATELLITE
                ? new Style.Builder().fromJson(SATELLITE_JSON)
                : new Style.Builder().fromUri(OPENFREEMAP_LIBERTY);
    }

    /** Atribusi wajib tampil di pojok peta. */
    @StringRes
    static int attribution(int type) {
        return type == SATELLITE ? R.string.map_attribution_satellite : R.string.map_attribution_standard;
    }

    /** Zoom terbesar per jenis peta. Vektor tetap tajam; Esri hanya punya tile sampai 19. */
    static double maxZoom(int type) {
        return type == SATELLITE ? 19.0 : 20.0;
    }
}
