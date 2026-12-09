package com.example.playon.db;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Satu kali pemakaian jatah pemulihan streak. */
@Entity(tableName = "streak_repairs",
        foreignKeys = @ForeignKey(entity = UserEntity.class,
                parentColumns = "id", childColumns = "userId",
                onDelete = ForeignKey.CASCADE),
        indices = @Index(value = {"userId", "repairedDate"}, unique = true))
public class StreakRepairEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    public long userId;
    public String repairedDate;          // yyyy-MM-dd, hari yang dianggap "aman"
    public long usedTs;                  // kapan tombol "Nyalakan lagi" ditekan
}
