package com.example.playon.db;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "runs",
        foreignKeys = {
                @ForeignKey(entity = UserEntity.class,
                        parentColumns = "id", childColumns = "userId",
                        onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = RouteEntity.class,
                        parentColumns = "id", childColumns = "routeId",
                        onDelete = ForeignKey.SET_NULL)},
        indices = {@Index(value = {"userId", "startTs"}), @Index("routeId")})
public class RunEntity {
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_FINISHED = "FINISHED";

    @PrimaryKey(autoGenerate = true) public long id;
    public long userId;
    public Long routeId;                 // null kalau lari bebas
    public String status;                // STATUS_RUNNING atau STATUS_FINISHED
    public long startTs, endTs;          // epoch millis
    public double targetDistM;           // 0 kalau lari bebas
    public int targetTimeS;              // 0 kalau tanpa target waktu
    public double actualDistM;
    public int durationS;                // tanpa waktu pause
    public int steps;                    // -1 kalau tidak ada
    public double elevGainM;
    public String aiSummary;             // null kalau belum ada
}
