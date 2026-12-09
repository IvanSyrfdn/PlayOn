package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import com.example.playon.model.GeoPoint;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TrackSmootherTest {

    @Test
    public void keepsEndpointsAndSize() {
        List<GeoPoint> in = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            in.add(new GeoPoint(i * 0.001, (i % 2) * 0.001));
        }
        List<GeoPoint> out = TrackSmoother.smooth(in);
        assertEquals(in.size(), out.size());
        assertEquals(in.get(0), out.get(0));
        assertEquals(in.get(9), out.get(9));
    }

    @Test
    public void zigzagIsFlattened() {
        List<GeoPoint> in = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            in.add(new GeoPoint(i * 0.001, (i % 2) * 0.001));
        }
        List<GeoPoint> out = TrackSmoother.smooth(in, 2);
        // Titik tengah: rata-rata 5 titik zigzag, jauh lebih dekat ke garis tengah.
        double mid = out.get(5).getLongitude();
        assertEquals(0.0005, mid, 0.0003);
    }

    @Test
    public void straightLineUnchanged() {
        List<GeoPoint> in = Arrays.asList(
                new GeoPoint(0, 0), new GeoPoint(1, 1), new GeoPoint(2, 2),
                new GeoPoint(3, 3), new GeoPoint(4, 4));
        List<GeoPoint> out = TrackSmoother.smooth(in);
        for (int i = 0; i < in.size(); i++) {
            assertEquals(in.get(i).getLatitude(), out.get(i).getLatitude(), 1e-12);
            assertEquals(in.get(i).getLongitude(), out.get(i).getLongitude(), 1e-12);
        }
    }

    @Test
    public void shortAndEmptyLists() {
        assertEquals(0, TrackSmoother.smooth(new ArrayList<>()).size());
        assertEquals(0, TrackSmoother.smooth(null).size());
        List<GeoPoint> two = Arrays.asList(new GeoPoint(0, 0), new GeoPoint(1, 1));
        assertEquals(two, TrackSmoother.smooth(two));
    }
}
