package com.example.playon.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.playon.data.ors.OrsRequest;
import com.example.playon.data.ors.OrsResponse;
import com.example.playon.model.Route;
import com.google.gson.Gson;

import org.junit.Test;

/** Konversi jawaban ORS: koordinat [lon, lat] harus jadi GeoPoint (lat, lon). */
public class RouteRepositoryOrsTest {

    private static final String SAMPLE = "{\"type\":\"FeatureCollection\",\"features\":[{"
            + "\"geometry\":{\"type\":\"LineString\",\"coordinates\":"
            + "[[112.7951,-7.2820],[112.7960,-7.2830],[112.7951,-7.2820]]},"
            + "\"properties\":{\"summary\":{\"distance\":5123.4,\"duration\":3600},"
            + "\"segments\":[{\"steps\":[{\"distance\":100.0,\"type\":11,"
            + "\"instruction\":\"Head north\",\"name\":\"Jalan Darmo\",\"way_points\":[0,1]},"
            + "{\"distance\":50.0,\"type\":1,\"instruction\":\"Turn right\","
            + "\"way_points\":[1,2]}]}]}}]}";

    @Test
    public void flipsLonLat() {
        OrsResponse res = new Gson().fromJson(SAMPLE, OrsResponse.class);
        Route r = RouteRepository.fromOrs(res);
        assertEquals(3, r.points.size());
        assertEquals(-7.2820, r.points.get(0).getLatitude(), 1e-9);
        assertEquals(112.7951, r.points.get(0).getLongitude(), 1e-9);
        assertEquals(-7.2830, r.points.get(1).getLatitude(), 1e-9);
        assertEquals(112.7960, r.points.get(1).getLongitude(), 1e-9);
    }

    @Test
    public void readsDistanceAndSteps() {
        Route r = RouteRepository.fromOrs(new Gson().fromJson(SAMPLE, OrsResponse.class));
        assertEquals(5123.4, r.distanceM, 1e-9);
        assertEquals(2, r.steps.size());
        assertEquals("Turn right", r.steps.get(1).instruction);
        assertEquals(1, r.steps.get(1).wayPointIndex);
    }

    @Test
    public void emptyResponseIsNull() {
        assertNull(RouteRepository.fromOrs(null));
        assertNull(RouteRepository.fromOrs(new Gson().fromJson("{\"features\":[]}",
                OrsResponse.class)));
    }

    @Test
    public void requestUsesLonLat() {
        OrsRequest req = OrsRequest.roundTrip(112.7951, -7.2820, 5000, 3, 7);
        String json = new Gson().toJson(req);
        assertTrue(json, json.contains("\"coordinates\":[[112.7951,-7.282]]"));
        assertTrue(json, json.contains("\"round_trip\":{\"length\":5000.0,\"points\":3,\"seed\":7}"));
    }

    @Test
    public void requestLanguageOnlyWhenSet() {
        String plain = new Gson().toJson(OrsRequest.roundTrip(112.79, -7.28, 5000, 3, 7));
        assertTrue(plain, !plain.contains("language"));
        String id = new Gson().toJson(OrsRequest.roundTrip(112.79, -7.28, 5000, 3, 7)
                .withLanguage("id"));
        assertTrue(id, id.contains("\"language\":\"id\""));
    }

    @Test
    public void autoNameFromStreetNames() {
        Route r = RouteRepository.fromOrs(new Gson().fromJson(SAMPLE, OrsResponse.class));
        assertEquals("Jalan Darmo", r.name);
        assertEquals("Jalan Darmo", r.steps.get(0).name);
    }

    @Test
    public void httpErrors() {
        assertEquals(RouteResult.Error.QUOTA, RouteRepository.errorForHttp(403));
        assertEquals(RouteResult.Error.RATE_LIMIT, RouteRepository.errorForHttp(429));
        assertEquals(RouteResult.Error.NOT_FOUND, RouteRepository.errorForHttp(404));
        assertEquals(RouteResult.Error.FAILED, RouteRepository.errorForHttp(500));
    }

    @Test
    public void nextSeedAlwaysDiffersAndInRange() {
        for (int prev = 0; prev <= RouteRepository.MAX_SEED; prev++) {
            for (int i = 0; i < 20; i++) {
                int next = RouteRepository.nextSeed(prev);
                assertNotEquals(prev, next);
                assertTrue(next >= 0 && next <= RouteRepository.MAX_SEED);
            }
        }
    }
}
