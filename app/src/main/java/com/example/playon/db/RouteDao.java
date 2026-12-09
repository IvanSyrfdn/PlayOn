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

    /**
     * Rute dari sumber yang sama dengan titik yang persis sama, supaya rute yang sama (jejak lari,
     * atau rute saran dari cache) tidak disimpan berkali-kali.
     */
    @Query("SELECT * FROM routes WHERE userId = :userId AND source = :source"
            + " AND pointsJson = :pointsJson ORDER BY saved DESC, id ASC LIMIT 1")
    RouteEntity findSame(long userId, String source, String pointsJson);

    @Query("UPDATE routes SET lastUsedTs = :ts WHERE id = :routeId AND userId = :userId")
    void markUsed(long userId, long routeId, long ts);

    @Query("UPDATE routes SET saved = :saved, name = :name WHERE id = :routeId AND userId = :userId")
    void setSaved(long userId, long routeId, boolean saved, String name);
}
