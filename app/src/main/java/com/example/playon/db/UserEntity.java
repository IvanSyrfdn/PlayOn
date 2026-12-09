package com.example.playon.db;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** Akun lokal. Password tidak pernah disimpan apa adanya, hanya hash PBKDF2 dan salt-nya. */
@Entity(tableName = "users", indices = @Index(value = "username", unique = true))
public class UserEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    public String username;              // unik di HP ini, disimpan huruf kecil
    public String passwordHash;          // Base64
    public String salt;                  // Base64
    public String name;                  // nama tampilan
    public String photoUri;              // path file foto di penyimpanan internal, null kalau tanpa foto
    public long createdTs;               // epoch millis
}
