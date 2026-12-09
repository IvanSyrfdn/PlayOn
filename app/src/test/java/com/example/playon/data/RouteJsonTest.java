package com.example.playon.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.example.playon.model.GeoPoint;

import java.util.Arrays;
import java.util.List;

public class RouteJsonTest {

    @Test
    public void bolakBalik_latDanLonTidakTertukar() {
        List<GeoPoint> in = Arrays.asList(new GeoPoint(-7.2575, 112.7521), new GeoPoint(-7.25, 112.76));
        String json = RouteJson.toJson(in);

        assertTrue(json.contains("\"lat\":-7.2575"));
        assertTrue(json.contains("\"lon\":112.7521"));

        List<GeoPoint> out = RouteJson.fromJson(json);
        assertEquals(2, out.size());
        assertEquals(-7.2575, out.get(0).getLatitude(), 1e-9);
        assertEquals(112.7521, out.get(0).getLongitude(), 1e-9);
        assertEquals(112.76, out.get(1).getLongitude(), 1e-9);
    }

    @Test
    public void kosongAtauNull_listKosong() {
        assertEquals(0, RouteJson.fromJson(null).size());
        assertEquals(0, RouteJson.fromJson("").size());
        assertEquals("[]", RouteJson.toJson(null));
    }
}
