package com.example.playon.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AiQueryTest {

    private static final double EPS = 1e-6;

    @Test
    public void readsPlainJson() {
        AiQuery q = AiQuery.fromJson("{\"distanceM\": 5000, \"timeS\": 1800, \"preference\": \"santai\"}");
        assertNotNull(q);
        assertEquals(5000, q.distanceM, EPS);
        assertEquals(1800, q.timeS);
        assertEquals("santai", q.preference);
        assertTrue(q.hasDistance());
    }

    @Test
    public void toleratesCodeFenceAndMissingKeys() {
        AiQuery q = AiQuery.fromJson("```json\n{\"distanceM\": 3200.4}\n```");
        assertNotNull(q);
        assertEquals(3200.4, q.distanceM, EPS);
        assertEquals(0, q.timeS);
        assertEquals("", q.preference);
    }

    @Test
    public void negativeOrWrongTypes_becomeZero() {
        AiQuery q = AiQuery.fromJson("{\"distanceM\": -10, \"timeS\": \"abc\", \"preference\": null}");
        assertNotNull(q);
        assertEquals(0, q.distanceM, EPS);
        assertEquals(0, q.timeS);
        assertFalse(q.hasDistance());
    }

    @Test
    public void notJson_returnsNull() {
        assertNull(AiQuery.fromJson("Maaf, saya tidak paham."));
        assertNull(AiQuery.fromJson(null));
        assertNull(AiQuery.fromJson("{rusak"));
        assertNull(AiQuery.fromJson("[1, 2]"));
    }

    @Test
    public void parserFallback_distanceAndTime() {
        AiQuery q = AiQuery.fromParser("5 km dalam 30 menit", Double.NaN);
        assertEquals(5000, q.distanceM, EPS);
        assertEquals(1800, q.timeS);
    }

    @Test
    public void parserFallback_timeOnly_estimatesDistanceFromPace() {
        // 30 menit dengan pace 6:00 → 5 km.
        AiQuery q = AiQuery.fromParser("lari 30 menit", 360);
        assertEquals(5000, q.distanceM, EPS);
        assertEquals(1800, q.timeS);
    }

    @Test
    public void parserFallback_timeOnly_noPace_usesDefault() {
        // 35 menit dengan pace acuan 7:00 → 5 km.
        assertEquals(5000, AiQuery.fromParser("35 menit", Double.NaN).distanceM, EPS);
    }

    @Test
    public void parserFallback_nothingUnderstood() {
        assertFalse(AiQuery.fromParser("rute yang teduh", 360).hasDistance());
    }

    @Test
    public void estimateDistance_roundsTo100m() {
        assertEquals(4300, AiQuery.estimateDistanceM(1500, 350), EPS);   // 4,285 km
        assertEquals(0, AiQuery.estimateDistanceM(0, 350), EPS);
    }
}
