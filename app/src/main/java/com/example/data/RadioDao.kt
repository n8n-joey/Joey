package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RadioDao {
    @Query("SELECT * FROM contacts ORDER BY frequency ASC")
    fun getAllContacts(): Flow<List<Contact>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: Contact)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContacts(contacts: List<Contact>)

    @Query("SELECT * FROM transmissions WHERE contactId = :contactId ORDER BY timestamp ASC")
    fun getTransmissionsForContact(contactId: Int): Flow<List<Transmission>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransmission(transmission: Transmission)

    @Query("DELETE FROM transmissions WHERE contactId = :contactId")
    suspend fun deleteTransmissionsForContact(contactId: Int)
}
