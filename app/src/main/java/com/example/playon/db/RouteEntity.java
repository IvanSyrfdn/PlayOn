package com.example.playon.db;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "routes",
        foreignKeys = @ForeignKey(entity = UserEntity.class,
                parentColumns = "id", childColumns = "userId",
                onDelete = ForeignKey.CASCADE),
        indices = @Index("userId"))
public class RouteEntity {
    public static final String SOURCE_GENERATED = "GENERATED";
    public static final String SOURCE_RECORDED = "RECORDED";

    @PrimaryKey(autoGenerate = true) public long id;
    public long userId;
    public String name;                  // null kalau belum diberi nama
    public String pointsJson;            // lihat data/RouteJson
    public double distanceM;
    public String source;                // SOURCE_GENERATED atau SOURCE_RECORDED
    public boolean saved;                // true kalau disimpan pengguna (muncul di "Saved")
    public long createdTs;
    public long lastUsedTs;              // 0 kalau belum pernah dipakai lari
}
