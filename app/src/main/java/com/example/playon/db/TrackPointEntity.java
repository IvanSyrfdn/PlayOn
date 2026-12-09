package com.example.playon.db;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "track_points",
        foreignKeys = @ForeignKey(entity = RunEntity.class,
                parentColumns = "id", childColumns = "runId",
                onDelete = ForeignKey.CASCADE),
        indices = @Index("runId"))
public class TrackPointEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    public long runId;
    public double lat, lon, alt;
    public long ts;                      // epoch millis
    public float accuracy;
    public int segment;                  // bertambah setiap kali lari di-pause
}
