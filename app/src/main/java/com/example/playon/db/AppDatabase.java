package com.example.playon.db;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {
        UserEntity.class,
        RunEntity.class,
        TrackPointEntity.class,
        RouteEntity.class,
        StreakRepairEntity.class},
        version = 1,
        exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    private static final String NAME = "playon.db";
    private static volatile AppDatabase instance;

    public abstract UserDao users();

    public abstract RunDao runs();

    public abstract TrackPointDao trackPoints();

    public abstract RouteDao routes();

    public abstract StreakRepairDao streakRepairs();

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(),
                                    AppDatabase.class, NAME)
                            // Belum ada rilis, jadi perubahan skema cukup membuat ulang database.
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return instance;
    }
}
