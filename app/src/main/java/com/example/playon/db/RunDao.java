package com.example.playon.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

/** Semua query selalu difilter dengan userId supaya data antar-akun tidak tercampur. */
@Dao
public interface RunDao {

    @Insert
    long insert(RunEntity run);

    @Update
    void update(RunEntity run);

    @Query("SELECT * FROM runs WHERE id = :runId AND userId = :userId")
    RunEntity findById(long userId, long runId);

    @Query("SELECT * FROM runs WHERE id = :runId AND userId = :userId")
    LiveData<RunEntity> observeById(long userId, long runId);

    /** Riwayat lari selesai, terbaru di atas. */
    @Query("SELECT * FROM runs WHERE userId = :userId AND status = 'FINISHED' ORDER BY startTs DESC")
    LiveData<List<RunEntity>> observeFinished(long userId);

    /** Lari selesai yang dimulai dalam rentang [fromTs, toTs). */
    @Query("SELECT * FROM runs WHERE userId = :userId AND status = 'FINISHED'"
            + " AND startTs >= :fromTs AND startTs < :toTs ORDER BY startTs ASC")
    LiveData<List<RunEntity>> observeFinishedBetween(long userId, long fromTs, long toTs);

    @Query("SELECT * FROM runs WHERE userId = :userId AND status = 'FINISHED' ORDER BY startTs ASC")
    List<RunEntity> finishedOldestFirst(long userId);

    /** Sesi yang belum selesai (app mati saat lari), untuk pemulihan. */
    @Query("SELECT * FROM runs WHERE userId = :userId AND status = 'RUNNING'"
            + " ORDER BY startTs DESC LIMIT 1")
    RunEntity findRunning(long userId);

    /** Rute yang paling sering dipakai lari selesai (saran "Rute favorit"), atau null. */
    @Query("SELECT routeId AS routeId, COUNT(*) AS uses FROM runs WHERE userId = :userId"
            + " AND status = 'FINISHED' AND routeId IS NOT NULL"
            + " GROUP BY routeId ORDER BY uses DESC, MAX(startTs) DESC LIMIT 1")
    RouteUse favoriteRoute(long userId);

    @Query("DELETE FROM runs WHERE id = :runId AND userId = :userId")
    int delete(long userId, long runId);
}
