package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transmissions")
data class Transmission(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val contactId: Int,
    val text: String,
    val isTx: Boolean, // true if user transmitted, false if received
    val timestamp: Long = System.currentTimeMillis(),
    val audioPath: String? = null
)
