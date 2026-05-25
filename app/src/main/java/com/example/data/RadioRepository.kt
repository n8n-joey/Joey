package com.example.data

import kotlinx.coroutines.flow.Flow

class RadioRepository(private val radioDao: RadioDao) {

    val allContacts: Flow<List<Contact>> = radioDao.getAllContacts()

    fun getTransmissionsForContact(contactId: Int): Flow<List<Transmission>> {
        return radioDao.getTransmissionsForContact(contactId)
    }

    suspend fun insertContact(contact: Contact) {
        radioDao.insertContact(contact)
    }

    suspend fun insertTransmission(transmission: Transmission) {
        radioDao.insertTransmission(transmission)
    }

    suspend fun deleteTransmissionsForContact(contactId: Int) {
        radioDao.deleteTransmissionsForContact(contactId)
    }

    suspend fun prepopulateIfNeeded() {
        val defaultContacts = listOf(
            Contact(
                id = 1,
                name = "Delta Base Dispatcher",
                frequency = "146.520 MHz",
                description = "Tactical command and emergency coordinator. Coordinates scout teams, patrols, and base logistics.",
                isOnline = true,
                isAi = true,
                personalityType = "DISPATCHER",
                avatarSeed = "alpha_green"
            ),
            Contact(
                id = 2,
                name = "Sector 7 Ranger (Ben)",
                frequency = "154.600 MHz",
                description = "Park ranger patrolling the remote northern woods. Friendly, outdoor guide, keeps watch on the local weather.",
                isOnline = true,
                isAi = true,
                personalityType = "RANGER",
                avatarSeed = "sierra_yellow"
            ),
            Contact(
                id = 3,
                name = "Squelch-9 Test Repeater",
                frequency = "144.390 MHz",
                description = "Diagnostic loopback audio repeater. Transmit your voice and hear it echoed back with typical VHF degradation.",
                isOnline = true,
                isAi = false,
                personalityType = "ECHO",
                avatarSeed = "repeater_gray"
            ),
            Contact(
                id = 4,
                name = "Deep Space Beacon",
                frequency = "446.000 MHz",
                description = "Eerie, high-frequency signal picked up from deep space. Emits synthesized pulses and cryptic celestial reports.",
                isOnline = true,
                isAi = true,
                personalityType = "ALIEN",
                avatarSeed = "alien_purple"
            ),
            Contact(
                id = 5,
                name = "Gemini AI Headquarters",
                frequency = "447.900 MHz",
                description = "Direct satellite link to Gemini Intelligence Command. Responds with hyper-intelligent, tactful radio briefings.",
                isOnline = true,
                isAi = true,
                personalityType = "GEMINI",
                avatarSeed = "gemini_teal"
            )
        )
        radioDao.insertContacts(defaultContacts)
    }
}
