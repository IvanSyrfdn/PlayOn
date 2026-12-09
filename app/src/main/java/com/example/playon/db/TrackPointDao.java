package com.example.playon.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface TrackPointDao {

    @Insert
    void insertAll(List<TrackPointEntity> points);

    /** TrackPoint satu run milik userId, urut waktu. Kosong kalau run itu milik akun lain. */
    @Query("SELECT tp.* FROM track_points tp INNER JOIN runs r ON r.id = tp.runId"
            + " WHERE tp.runId = :runId AND r.userId = :userId ORDER BY tp.ts ASC, tp.id ASC")
    List<TrackPointEntity> forRun(long userId, long runId);

    @Query("SELECT COUNT(*) FROM track_points WHERE runId = :runId")
    int countForRun(long runId);
}
