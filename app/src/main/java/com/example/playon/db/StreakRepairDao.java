package com.example.playon.db;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface StreakRepairDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(StreakRepairEntity repair);

    @Query("SELECT * FROM streak_repairs WHERE userId = :userId ORDER BY repairedDate ASC")
    List<StreakRepairEntity> forUser(long userId);
}
