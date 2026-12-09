package com.example.playon.domain;

import static org.junit.Assert.assertEquals;

import com.example.playon.db.TrackPointEntity;
import com.example.playon.model.Split;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class SplitCalculatorTest {

    // Meter per derajat lintang untuk bumi dengan radius 6.371 km.
    private static final double M_PER_DEG_LAT = 6371000.0 * Math.PI / 180.0;
    private static final double START_LAT = -7.2575;
    private static final double START_LON = 112.7521;
    private static final long T0 = 1_700_000_000_000L;

    private static TrackPointEntity point(double northM, long ts, int segment) {
        TrackPointEntity p = new TrackPointEntity();
        p.lat = START_LAT + northM / M_PER_DEG_LAT;
        p.lon = START_LON;
        p.ts = ts;
        p.accuracy = 5f;
        p.segment = segment;
        return p;
    }

    /** Titik bergerak lurus ke utara dengan kecepatan tetap, satu titik per detik. */
    private static List<TrackPointEntity> straightRun(double totalM, double speedMps) {
        List<TrackPointEntity> points = new ArrayList<>();
        int seconds = (int) Math.ceil(totalM / speedMps);
        for (int i = 0; i <= seconds; i++) {
            points.add(point(i * speedMps, T0 + i * 1000L, 0));
        }
        return points;
    }

    @Test
    public void duaSetengahKm_3mps_duaSplitPace333() {
        List<Split> splits = SplitCalculator.splits(straightRun(2500, 3.0));

        assertEquals(2, splits.size());
        for (int i = 0; i < splits.size(); i++) {
            Split s = splits.get(i);
            assertEquals(i + 1, s.km);
            assertEquals(333.3, s.paceSecPerKm, 1.0);
            assertEquals(333, s.durationS, 1);
        }
    }

    @Test
    public void kurangDari1km_tidakAdaSplit() {
        assertEquals(0, SplitCalculator.splits(straightRun(900, 3.0)).size());
    }

    @Test
    public void listKosong_tidakAdaSplit() {
        assertEquals(0, SplitCalculator.splits(new ArrayList<>()).size());
    }

    @Test
    public void pauseDiTengahKm_waktuPauseTidakIkutTerhitung() {
        // Segmen 0: 0 sampai 600 m dalam 200 detik (3 m/s).
        // Pause 5 menit, lalu segmen 1: lanjut dari 600 m sampai 1500 m dalam 300 detik.
        List<TrackPointEntity> points = new ArrayList<>();
        for (int i = 0; i <= 200; i++) {
            points.add(point(i * 3.0, T0 + i * 1000L, 0));
        }
        long resumeTs = T0 + 200_000L + 300_000L;
        for (int i = 0; i <= 300; i++) {
            points.add(point(600 + i * 3.0, resumeTs + i * 1000L, 1));
        }

        List<Split> splits = SplitCalculator.splits(points);

        assertEquals(1, splits.size());
        assertEquals(333.3, splits.get(0).paceSecPerKm, 1.0);
    }

    @Test
    public void jarakSaatPause_tidakIkutTerhitung() {
        // Segmen 0 berakhir di 600 m. Saat pause, pelari berpindah 200 m (misalnya jalan kaki),
        // lalu segmen 1 mulai dari 800 m. Jarak 600 ke 800 m tidak boleh dihitung.
        List<TrackPointEntity> points = new ArrayList<>();
        for (int i = 0; i <= 200; i++) {
            points.add(point(i * 3.0, T0 + i * 1000L, 0));
        }
        long resumeTs = T0 + 400_000L;
        for (int i = 0; i <= 100; i++) {
            points.add(point(800 + i * 3.0, resumeTs + i * 1000L, 1));
        }

        // Jarak bergerak = 600 + 300 = 900 m, jadi belum ada km penuh.
        assertEquals(0, SplitCalculator.splits(points).size());
    }
}
