package com.example.playon.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface RouteDao {

    @Insert
    long insert(RouteEntity route);

    @Update
    void update(RouteEntity route);

    @Query("SELECT * FROM routes WHERE id = :routeId AND userId = :userId")
    RouteEntity findById(long userId, long routeId);

    /** Rute yang disimpan pengguna, terakhir dipakai di atas. */
    @Query("SELECT * FROM routes WHERE userId = :userId AND saved = 1"
            + " ORDER BY lastUsedTs DESC, createdTs DESC")
    LiveData<List<RouteEntity>> observeSaved(long userId);

    /** Rute RECORDED dengan titik yang persis sama (jejak lari yang sudah pernah dijadikan rute). */
    @Query("SELECT * FROM routes WHERE userId = :userId AND source = 'RECORDED'"
            + " AND pointsJson = :pointsJson LIMIT 1")
    RouteEntity findRecorded(long userId, String pointsJson);

    @Query("UPDATE routes SET lastUsedTs = :ts WHERE id = :routeId AND userId = :userId")
    void markUsed(long userId, long routeId, long ts);

    @Query("UPDATE routes SET saved = :saved, name = :name WHERE id = :routeId AND userId = :userId")
    void setSaved(long userId, long routeId, boolean saved, String name);
}
