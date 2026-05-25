package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.RadioAudioController
import com.example.data.Contact
import com.example.data.RadioDatabase
import com.example.data.RadioRepository
import com.example.data.Transmission
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

enum class RadioState {
    STANDBY, TRANSMITTING, RECEIVING, OFF
}

class RadioViewModel(application: Application) : AndroidViewModel(application) {

    private val database = RadioDatabase.getDatabase(application)
    private val repository = RadioRepository(database.radioDao)

    private val audioController = RadioAudioController(application) {
        _statusMessage.value = "Squelch Open - Ready"
    }

    private val _isRadioOn = MutableStateFlow(true)
    val isRadioOn: StateFlow<Boolean> = _isRadioOn.asStateFlow()

    private val _radioState = MutableStateFlow(RadioState.STANDBY)
    val radioState: StateFlow<RadioState> = _radioState.asStateFlow()

    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())
    val contacts: StateFlow<List<Contact>> = _contacts.asStateFlow()

    private val _selectedContact = MutableStateFlow<Contact?>(null)
    val selectedContact: StateFlow<Contact?> = _selectedContact.asStateFlow()

    private val _transmissions = MutableStateFlow<List<Transmission>>(emptyList())
    val transmissions: StateFlow<List<Transmission>> = _transmissions.asStateFlow()

    private val _currentFrequency = MutableStateFlow("146.520 MHz")
    val currentFrequency: StateFlow<String> = _currentFrequency.asStateFlow()

    private val _statusMessage = MutableStateFlow("Initializing system...")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private var currentRecordingFile: File? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    init {
        viewModelScope.launch {
            try {
                // Prepopulate database with realistic receivers
                repository.prepopulateIfNeeded()
                
                // Collect contacts list
                repository.allContacts.collect { contactList ->
                    _contacts.value = contactList
                    if (_selectedContact.value == null && contactList.isNotEmpty()) {
                        selectContact(contactList.first())
                    }
                }
            } catch (e: Exception) {
                Log.e("RadioViewModel", "Error starting contacts collection", e)
            }
        }
    }

    fun setInputText(text: String) {
        _inputText.value = text
    }

    fun toggleRadioPower() {
        if (_isRadioOn.value) {
            // Power off
            audioController.stopPlayback()
            audioController.stopRecording()
            _isRadioOn.value = false
            _radioState.value = RadioState.OFF
            _statusMessage.value = "TRANSCEIVER POWER OFF"
        } else {
            // Power on
            _isRadioOn.value = true
            _radioState.value = RadioState.STANDBY
            _statusMessage.value = "SQUELCH OK - STANDBY"
            audioController.playStaticBurst(300)
        }
    }

    fun selectContact(contact: Contact) {
        if (!_isRadioOn.value) return
        _selectedContact.value = contact
        _currentFrequency.value = contact.frequency
        _statusMessage.value = "Tuned to ${contact.name}"
        
        // Play rotary dial feedback click
        audioController.playMicKeyBeep()
        audioController.playStaticBurst(150)

        // Observe transmissions for this contact
        viewModelScope.launch {
            repository.getTransmissionsForContact(contact.id).collect { logs ->
                _transmissions.value = logs
            }
        }
    }

    fun startTransmitting() {
        if (!_isRadioOn.value) return
        if (_radioState.value != RadioState.STANDBY) return

        _radioState.value = RadioState.TRANSMITTING
        _statusMessage.value = "TX TRANSMITTING..."
        
        // Play mic key beep click
        audioController.playMicKeyBeep {
            currentRecordingFile = audioController.startRecording()
        }
    }

    fun stopTransmitting() {
        if (!_isRadioOn.value) return
        if (_radioState.value != RadioState.TRANSMITTING) return

        val recordedFile = audioController.stopRecording()
        _statusMessage.value = "Sending transmission..."
        
        // Play Roger Beep click
        audioController.playRogerBeep {
            viewModelScope.launch {
                val inputMsg = _inputText.value.trim()
                val finalMsg = if (inputMsg.isNotEmpty()) inputMsg else "Voice Transmission"
                
                val currentContact = _selectedContact.value ?: return@launch
                
                // Save user transmission in database
                val tx = Transmission(
                    contactId = currentContact.id,
                    text = finalMsg,
                    isTx = true,
                    audioPath = recordedFile?.absolutePath
                )
                repository.insertTransmission(tx)
                _inputText.value = "" // clear input

                // Trigger recipient reply processing
                processReception(currentContact, finalMsg, recordedFile)
            }
        }
    }

    /**
     * Trigger simulated or API transmission in text override mode
     */
    fun transmitText() {
        if (!_isRadioOn.value) return
        val currentContact = _selectedContact.value ?: return
        val text = _inputText.value.trim()
        if (text.isEmpty()) return

        _radioState.value = RadioState.TRANSMITTING
        _statusMessage.value = "TX TRANSMITTING (TEXT)..."

        audioController.playMicKeyBeep {
            _radioState.value = RadioState.STANDBY
            audioController.playRogerBeep {
                viewModelScope.launch {
                    val tx = Transmission(
                        contactId = currentContact.id,
                        text = text,
                        isTx = true,
                        audioPath = null
                    )
                    repository.insertTransmission(tx)
                    _inputText.value = "" // clear input
                    
                    processReception(currentContact, text, null)
                }
            }
        }
    }

    fun playPastTransmission(transmission: Transmission) {
        if (!_isRadioOn.value) return
        val path = transmission.audioPath
        if (path != null) {
            _statusMessage.value = "Playing back transmission log..."
            audioController.playAudioPath(path) {
                _statusMessage.value = "Ready"
            }
        }
    }

    fun clearLogForActiveContact() {
        val currentContact = _selectedContact.value ?: return
        viewModelScope.launch {
            repository.deleteTransmissionsForContact(currentContact.id)
            _statusMessage.value = "Cleared logs"
        }
    }

    private fun processReception(contact: Contact, userMessage: String, userAudio: File?) {
        _radioState.value = RadioState.RECEIVING
        _statusMessage.value = "RX SEARCHING CH..."

        // Start receiving squelch noise burst
        audioController.playPipelinedStaticBurst(250) {
            mainHandler.postDelayed({
                viewModelScope.launch {
                    val replyText = generateReplyText(contact, userMessage)
                    
                    val rx = Transmission(
                        contactId = contact.id,
                        text = replyText,
                        isTx = false,
                        audioPath = null // Voice synthesised dynamically or echo
                    )
                    repository.insertTransmission(rx)
                    _statusMessage.value = "RX BROADCASTING"

                    if (contact.personalityType == "ECHO" && userAudio != null) {
                        // Echo station repeats user actual voice
                        audioController.playAudioFile(userAudio) {
                            settleToStandby()
                        }
                    } else {
                        // AI operators speak via TTS
                        audioController.speakTts(replyText) {
                            settleToStandby()
                        }
                    }
                }
            }, 800) // Small static delay before active operator keys mic
        }
    }

    private fun settleToStandby() {
        audioController.playRogerBeep {
            audioController.playPipelinedStaticBurst(200) {
                _radioState.value = RadioState.STANDBY
                _statusMessage.value = "Squelch Open - Ready"
            }
        }
    }

    private suspend fun generateReplyText(contact: Contact, userMessage: String): String = withContext(Dispatchers.IO) {
        val apikey = BuildConfig.GEMINI_API_KEY
        
        // If it's a GEMINI personality and we have a valid key, query Gemini API!
        if (contact.personalityType == "GEMINI" && apikey.isNotEmpty() && apikey != "MY_GEMINI_API_KEY") {
            try {
                val prompt = """
                    You are Gemini Command, a high-tech orbital radio relay station. 
                    The user transmitted this message: "$userMessage". 
                    Respond as a tactical, high-tech walkie-talkie operator. 
                    Be extremely concise (under 25 words). 
                    Include standard walkie talkie phrasing like "Roger", "Copy", "Wilco", or "Over". 
                    Do not use formatting like bolding or list items. Keep it plain text.
                """.trimIndent()

                val jsonPayload = """
                    {
                      "contents": [
                        {
                          "parts": [
                            {"text": "${prompt.replace("\"", "\\\"").replace("\n", "\\n")}"}
                          ]
                        }
                      ],
                      "generationConfig": {
                        "temperature": 0.5,
                        "maxOutputTokens": 60
                      }
                    }
                """.trimIndent()

                val body = jsonPayload.toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apikey")
                    .post(body)
                    .build()

                val response = okHttpClient.newCall(request).execute()
                val bodyStr = response.body?.string() ?: ""
                
                @Suppress("UNCHECKED_CAST")
                val responseMap = moshi.adapter(Any::class.java).fromJson(bodyStr) as? Map<String, Any>
                val candidates = responseMap?.get("candidates") as? List<Any>
                val firstCandidate = candidates?.getOrNull(0) as? Map<String, Any>
                val content = firstCandidate?.get("content") as? Map<String, Any>
                val parts = content?.get("parts") as? List<Any>
                val firstPart = parts?.getOrNull(0) as? Map<String, Any>
                val text = firstPart?.get("text") as? String
                
                if (!text.isNullOrBlank()) {
                    return@withContext text.trim()
                }
            } catch (e: Exception) {
                Log.e("RadioViewModel", "Gemini API call failed, falling back to local protocol", e)
            }
        }

        // Offline protocol fallback based on contact persona
        return@withContext getOfflineResponse(contact, userMessage)
    }

    private fun getOfflineResponse(contact: Contact, userMessage: String): String {
        val cleanMsg = userMessage.lowercase()
        return when (contact.personalityType) {
            "ECHO" -> {
                "Squelch Test Station: Repeat check completed. Loopback matches incoming feed. Echo out."
            }
            "DISPATCHER" -> {
                when {
                    cleanMsg.contains("help") || cleanMsg.contains("emergency") -> {
                        "Delta Base to Mobile-1! Emergency request noted. Hold position, dispatching scout unit to your vector immediately! Over."
                    }
                    cleanMsg.contains("status") || cleanMsg.contains("report") -> {
                        "Delta Base copy. All sectors reporting clean airwaves. Grid 4 checkpoint is secure. Update your GPS log. Over."
                    }
                    cleanMsg.contains("weather") || cleanMsg.contains("rain") -> {
                        "Delta Base: Atmospheric scanner indicates clear skies over grid 2, minor clouds coming from west. Over."
                    }
                    else -> {
                        val dispatcherReplies = listOf(
                            "Delta Base copy. Grid is quiet. Maintain standard operating simplex channel. Out.",
                            "Copy that, Mobile-1. Squelch tail is clear. Keep channel open for logistical scouts. Over.",
                            "Mobile-1, this is Delta Base. Roger that. Keep moving to checkpoint Sierra. Out."
                        )
                        dispatcherReplies.random()
                    }
                }
            }
            "RANGER" -> {
                when {
                    cleanMsg.contains("weather") || cleanMsg.contains("storm") || cleanMsg.contains("rain") -> {
                        "Ranger Ben here. Barometer is falling fast, high chance of severe thunder cells heading into Valley Sector. Direct yourself to safe high ground! Over."
                    }
                    cleanMsg.contains("bear") || cleanMsg.contains("animal") -> {
                        "Ranger Ben: Affirmative, active black bear warnings around sector 7 trails. Keep campfire locked down and food packed. Over."
                    }
                    else -> {
                        val rangerReplies = listOf(
                            "Roger copy. Clear feed from the valley. Wood trails are dry. Ranger Ben out.",
                            "Copy that transmission. Loud and clear signal. Stay on trail 3, ranger station is online. Over.",
                            "Affirmative signal check 5 by 5. Wildfires risk is currently low. Ranger crew is resting. Ranger Ben over."
                        )
                        rangerReplies.random()
                    }
                }
            }
            "ALIEN" -> {
                val alienReplies = listOf(
                    "SKRZZ... CELESTIAL BEACON RECEIVED... FREQUENCY TUNING MATCHED... SIGNAL LOCKED OVER...",
                    "HUMMZZ... UNKNOWN SIGNATURE DETECTED... SYSTEMS ONLINE... VOID SCAN CHANNELS ECHO... OUT.",
                    "S-Q-U-E-L-C-H INTENSIFIED... ORBITAL COMPLIANCE IS SATISFACTORY... TRANSMIT AGAIN OVER."
                )
                alienReplies.random()
            }
            "GEMINI" -> {
                // Default local satellite backup when key not entered
                when {
                    cleanMsg.contains("help") -> {
                        "Gemini Command local link. We copy your emergency beacon. Satellite telemetry is broadcasting location status. Keep safe. Over."
                    }
                    cleanMsg.contains("capabilities") || cleanMsg.contains("ai") -> {
                        "Gemini Command: Standing by with 1.5 million token contextual telemetry. Supply direct prompt, we will analyze. Over."
                    }
                    else -> {
                        listOf(
                            "Gemini Satellite local link: Signal strong. Interactive neural backup is active. Out.",
                            "Gemini Command to Mobile-1. Main frame online. Recommend standard radio communications. Over.",
                            "Roger copy. Dynamic satellite link established. Re-transmitting localized coordinates. Over."
                        ).random()
                    }
                }
            }
            else -> "Simplex transceiver terminal has noted your carrier wave. Repeat signal check. Over."
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioController.release()
    }
}
