package com.example.playon.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class AppDatabaseTest {

    private AppDatabase db;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase.class).build();
    }

    @After
    public void tearDown() {
        db.close();
    }

    private long user(String username) {
        UserEntity u = new UserEntity();
        u.username = username;
        u.passwordHash = "h";
        u.salt = "s";
        u.name = username;
        return db.users().insert(u);
    }

    private long finishedRun(long userId, long startTs) {
        RunEntity r = new RunEntity();
        r.userId = userId;
        r.status = RunEntity.STATUS_FINISHED;
        r.startTs = startTs;
        r.steps = -1;
        return db.runs().insert(r);
    }

    private List<TrackPointEntity> points(long runId, int n) {
        List<TrackPointEntity> list = new ArrayList<>();
        for (int i = n - 1; i >= 0; i--) {   // sengaja terbalik, query harus mengurutkan
            TrackPointEntity p = new TrackPointEntity();
            p.runId = runId;
            p.lat = -7.25 + i * 1e-5;
            p.lon = 112.75;
            p.ts = 1_000_000L + i * 1000L;
            list.add(p);
        }
        return list;
    }

    @Test
    public void seratusTitik_kembaliUrutWaktu() {
        long u = user("a");
        long run = finishedRun(u, 1);
        db.trackPoints().insertAll(points(run, 100));

        List<TrackPointEntity> out = db.trackPoints().forRun(u, run);
        assertEquals(100, out.size());
        for (int i = 1; i < out.size(); i++) {
            assertEquals(out.get(i - 1).ts + 1000L, out.get(i).ts);
        }
    }

    @Test
    public void hapusRun_ikutMenghapusTitik() {
        long u = user("a");
        long run = finishedRun(u, 1);
        db.trackPoints().insertAll(points(run, 10));

        assertEquals(1, db.runs().delete(u, run));
        assertEquals(0, db.trackPoints().countForRun(run));
    }

    @Test
    public void akunB_tidakMelihatDataAkunA() {
        long a = user("a");
        long b = user("b");
        long runA = finishedRun(a, 1);
        db.trackPoints().insertAll(points(runA, 5));

        assertNull(db.runs().findById(b, runA));
        assertEquals(0, db.trackPoints().forRun(b, runA).size());
        assertEquals(0, db.runs().finishedOldestFirst(b).size());
        assertEquals(0, db.runs().delete(b, runA));
        assertNotNull(db.runs().findById(a, runA));
    }

    @Test
    public void usernameSama_ditolak() {
        user("budi");
        try {
            user("budi");
            fail("username kembar seharusnya ditolak");
        } catch (SQLiteConstraintException expected) {
            // ok
        }
    }

    @Test
    public void hapusRute_runTetapAdaDenganRouteIdNull() {
        long u = user("a");
        RouteEntity route = new RouteEntity();
        route.userId = u;
        route.pointsJson = "[]";
        route.source = RouteEntity.SOURCE_GENERATED;
        long routeId = db.routes().insert(route);

        RunEntity r = new RunEntity();
        r.userId = u;
        r.routeId = routeId;
        r.status = RunEntity.STATUS_FINISHED;
        long runId = db.runs().insert(r);

        db.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM routes WHERE id = " + routeId);
        assertNull(db.runs().findById(u, runId).routeId);
    }

    @Test
    public void ruteSaranYangSama_terhitungSatuFavorit() {
        long u = user("a");
        long b = user("b");
        String json = "[[-7.28,112.79],[-7.281,112.791]]";
        RouteEntity route = new RouteEntity();
        route.userId = u;
        route.pointsJson = json;
        route.source = RouteEntity.SOURCE_GENERATED;
        long routeId = db.routes().insert(route);

        // Rute yang sama dari cache saran ditemukan lagi, bukan dibuat baris baru.
        assertEquals(routeId, db.routes().findSame(u, RouteEntity.SOURCE_GENERATED, json).id);
        assertNull(db.routes().findSame(u, RouteEntity.SOURCE_RECORDED, json));
        assertNull(db.routes().findSame(b, RouteEntity.SOURCE_GENERATED, json));

        for (int i = 0; i < 3; i++) {
            RunEntity r = new RunEntity();
            r.userId = u;
            r.routeId = routeId;
            r.status = RunEntity.STATUS_FINISHED;
            r.startTs = i;
            db.runs().insert(r);
        }
        RouteUse use = db.runs().favoriteRoute(u);
        assertEquals(routeId, use.routeId);
        assertEquals(3, use.uses);
    }
}
