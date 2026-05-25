package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class Contact(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val frequency: String, // e.g. "146.520"
    val description: String,
    val isOnline: Boolean,
    val isAi: Boolean,
    val personalityType: String, // "DISPATCHER", "ECHO", "RANGER", "ALIEN"
    val avatarSeed: String
)
