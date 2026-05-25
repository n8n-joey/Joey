package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.Contact
import com.example.data.Transmission
import com.example.viewmodel.RadioState
import com.example.viewmodel.RadioViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import kotlin.random.Random

// Vibrant Palette Theme Color Specification
val VibBg = Color(0xFFFFF8F6)
val VibWhite = Color(0xFFFFFFFF)
val VibOrangePrimary = Color(0xFFF97316) // orange-500
val VibOrangeDark = Color(0xFFEA580C) // orange-600
val VibOrangeLight = Color(0xFFFB923C) // orange-400
val VibOrangeBg = Color(0xFFFFEDD5) // orange-100
val VibOrangeSoftBorder = Color(0xFFFFEBE5) // very light warm orange-50/100
val VibSlate900 = Color(0xFF0F172A) // slate-900
val VibSlate800 = Color(0xFF1E293B) // slate-800
val VibSlate500 = Color(0xFF64748B) // slate-500
val VibSlate400 = Color(0xFF94A3B8) // slate-400
val VibGreen500 = Color(0xFF22C55E) // green-500 active dot
val VibGreen100 = Color(0xFFDCFCE7) // green-100

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalkieTalkieUi(viewModel: RadioViewModel) {
    val context = LocalContext.current
    val isRadioOn by viewModel.isRadioOn.collectAsState()
    val radioState by viewModel.radioState.collectAsState()
    val contacts by viewModel.contacts.collectAsState()
    val selectedContact by viewModel.selectedContact.collectAsState()
    val transmissions by viewModel.transmissions.collectAsState()
    val frequency by viewModel.currentFrequency.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val inputText by viewModel.inputText.collectAsState()

    var cameraOrMicPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraOrMicPermissionGranted = granted
        if (granted) {
            viewModel.setInputText("")
        }
    }

    // Attempt to request permission silently on first interaction if missing
    LaunchedEffect(Unit) {
        if (!cameraOrMicPermissionGranted) {
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = "RADIO STATUS",
                            color = VibOrangeDark.copy(alpha = 0.6f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "AirSync",
                            color = VibSlate900,
                            fontWeight = FontWeight.Black,
                            fontSize = 24.sp,
                            letterSpacing = (-0.5).sp
                        )
                    }
                },
                actions = {
                    // Modern status pill mimicking the beautiful web design
                    val pulseTransition = rememberInfiniteTransition(label = "StatusPulse")
                    val pulseAlpha by pulseTransition.animateFloat(
                        initialValue = 0.4f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "PulseAlpha"
                    )

                    val dotColor = if (isRadioOn) {
                        if (radioState == RadioState.TRANSMITTING) Color.Red else VibGreen500
                    } else {
                        Color.Gray
                    }

                    val dynamicLabelText = if (isRadioOn) {
                        "FREQ $frequency"
                    } else {
                        "OFFLINE"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .background(VibOrangeBg, RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor.copy(alpha = if (isRadioOn) pulseAlpha else 1.0f))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dynamicLabelText,
                            color = VibOrangeDark,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    // Floating Power switch next to status
                    IconButton(
                        onClick = { viewModel.toggleRadioPower() },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(36.dp)
                            .background(if (isRadioOn) VibOrangeDark else Color(0xFFE2E8F0), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = "Power switch toggle",
                            tint = if (isRadioOn) Color.White else VibSlate500,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VibBg,
                    titleContentColor = VibSlate900
                )
            )
        },
        containerColor = VibBg
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(VibBg)
        ) {
            val isWide = maxWidth >= 680.dp

            if (isWide) {
                // Expanded / Wide layout (Tablet/Landscape) - List-Detail Canonical pattern
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Left Column: Modern central PTT transceiver console
                    Box(
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        RadioHardwareWidget(
                            viewModel = viewModel,
                            isRadioOn = isRadioOn,
                            radioState = radioState,
                            frequency = frequency,
                            statusMessage = statusMessage,
                            selectedContact = selectedContact,
                            transmissions = transmissions,
                            inputText = inputText,
                            micPermissionGranted = cameraOrMicPermissionGranted,
                            requestMicPermission = { launcher.launch(Manifest.permission.RECORD_AUDIO) }
                        )
                    }

                    // Right Column: Channel Directory (Contacts List) and logs
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight()
                            .background(VibWhite, RoundedCornerShape(24.dp))
                            .border(1.dp, VibOrangeSoftBorder, RoundedCornerShape(24.dp))
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CHANNEL DIRECTORY",
                                color = VibSlate900,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "${contacts.count { it.name.isNotEmpty() }} ONLINE",
                                color = VibOrangeDark,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        ContactsListSection(
                            contacts = contacts,
                            selectedContact = selectedContact,
                            isRadioOn = isRadioOn,
                            onContactSelected = { viewModel.selectContact(it) }
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = "TRANSMISSION HISTORY",
                            color = VibSlate900,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        TransmissionLogSection(
                            transmissions = transmissions,
                            isRadioOn = isRadioOn,
                            onPlayWord = { viewModel.playPastTransmission(it) },
                            onClearHistory = { viewModel.clearLogForActiveContact() }
                        )
                    }
                }
            } else {
                // Narrow layout (Mobile/Portrait) with high-fidelity rounded panels
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top: Vibrantly styled core device
                    Box(
                        modifier = Modifier
                            .weight(1.3f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        RadioHardwareWidget(
                            viewModel = viewModel,
                            isRadioOn = isRadioOn,
                            radioState = radioState,
                            frequency = frequency,
                            statusMessage = statusMessage,
                            selectedContact = selectedContact,
                            transmissions = transmissions,
                            inputText = inputText,
                            micPermissionGranted = cameraOrMicPermissionGranted,
                            requestMicPermission = { launcher.launch(Manifest.permission.RECORD_AUDIO) }
                        )
                    }

                    // Bottom: Navigation / Directory Tabs
                    var activeTab by remember { mutableStateOf(0) } // 0 = Operators, 1 = Audio History

                    Column(
                        modifier = Modifier
                            .weight(0.7f)
                            .fillMaxWidth()
                            .background(VibWhite, RoundedCornerShape(24.dp))
                            .border(1.dp, VibOrangeSoftBorder, RoundedCornerShape(24.dp))
                            .padding(12.dp)
                    ) {
                        TabRow(
                            selectedTabIndex = activeTab,
                            containerColor = Color.Transparent,
                            contentColor = VibOrangePrimary,
                            indicator = { tabPositions ->
                                TabRowDefaults.Indicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[activeTab]),
                                    color = VibOrangePrimary
                                )
                            }
                        ) {
                            Tab(
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                text = { Text("OPERATORS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (activeTab == 0) VibSlate900 else VibSlate400) }
                            )
                            Tab(
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 },
                                text = { Text("RADIO HISTORY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (activeTab == 1) VibSlate900 else VibSlate400) }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (activeTab == 0) {
                            ContactsListSection(
                                contacts = contacts,
                                selectedContact = selectedContact,
                                isRadioOn = isRadioOn,
                                onContactSelected = { viewModel.selectContact(it) }
                            )
                        } else {
                            TransmissionLogSection(
                                transmissions = transmissions,
                                isRadioOn = isRadioOn,
                                onPlayWord = { viewModel.playPastTransmission(it) },
                                onClearHistory = { viewModel.clearLogForActiveContact() }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Animated dynamic wave bars mimicking CSS transition bars in the HTML design.
 */
@Composable
fun AnimatedEqualizerWave(isPlaying: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "Equalizer")

    val h1 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(220, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h1"
    )
    val h2 by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(310, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h2"
    )
    val h3 by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(180, easing = FastOutLinearInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h3"
    )
    val h4 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(260, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h4"
    )
    val h5 by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(350, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "h5"
    )

    Row(
        modifier = Modifier
            .height(24.dp)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        val heights = listOf(h1, h2, h3, h4, h5)
        heights.forEachIndexed { index, animVal ->
            val scale = if (isPlaying) animVal else 0.15f
            val barHeight = (24 * scale).coerceAtLeast(3f).dp
            val alphaVal = if (isPlaying) 1.0f else 0.3f

            val color = when (index) {
                0 -> Color(0xFFFFE0B2) // orange-100
                1 -> Color(0xFFFFB74D) // orange-300
                2 -> Color(0xFFFF8A65) // deep-orange-300
                3 -> Color(0xFFF97316) // orange-500
                else -> Color(0xFFFFCC80) // orange-200
            }

            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color.copy(alpha = alphaVal))
            )
        }
    }
}

/**
 * Visual design representing the physical, rugged military Walkie-Talkie chassis unit.
 */
@Composable
fun RadioHardwareWidget(
    viewModel: RadioViewModel,
    isRadioOn: Boolean,
    radioState: RadioState,
    frequency: String,
    statusMessage: String,
    selectedContact: Contact?,
    transmissions: List<Transmission>,
    inputText: String,
    micPermissionGranted: Boolean,
    requestMicPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxHeight()
            .shadow(6.dp, RoundedCornerShape(28.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(VibWhite, Color(0xFFFFFDFC))
                ),
                shape = RoundedCornerShape(28.dp)
            )
            .border(1.dp, VibOrangeSoftBorder, RoundedCornerShape(28.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // TOP CARD HEADER: "Currently Talking" status & Equalizer visualizer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CURRENTLY TALKING",
                        color = VibSlate400,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (isRadioOn) {
                            if (radioState == RadioState.RECEIVING) {
                                selectedContact?.name ?: "Remote Stream"
                            } else if (radioState == RadioState.TRANSMITTING) {
                                "User (TX)"
                            } else {
                                selectedContact?.name ?: "No Operator"
                            }
                        } else {
                            "Airwaves Silent"
                        },
                        style = TextStyle(
                            color = VibSlate800,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Cozy beautiful equalizer wave
                val isActiveWave = isRadioOn && (radioState == RadioState.RECEIVING || radioState == RadioState.TRANSMITTING)
                AnimatedEqualizerWave(isPlaying = isActiveWave)
            }
        }

        // GLASS SCREEN (Off-White Screen displaying Digital Squelch Info & Waveform line drawing)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(115.dp)
                .background(Color(0xFFFFFBFB), RoundedCornerShape(16.dp))
                .border(1.dp, VibOrangeSoftBorder, RoundedCornerShape(16.dp))
                .padding(10.dp)
        ) {
            if (isRadioOn) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "FREQ: $frequency",
                            color = VibOrangeDark,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "SQL: OPEN",
                            color = Color(0xFFD97706),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // CRT representation colored in warm Orange stroke!
                    RadioWaveformVisualizer(radioState)

                    Spacer(modifier = Modifier.weight(1f))

                    // Scroller status bar layout
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFFFF2EE), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Status description",
                            tint = VibOrangePrimary,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = statusMessage.uppercase(Locale.ROOT),
                            color = VibSlate800,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TRANSCEIVER OFFLINE\nTOGGLE POWER INPUT TO ACTIVATE",
                        color = VibSlate400,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // THE PUSH TO TALK FLOATING BUTTON WITH CONCENTRIC GLOWS
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            var isBeingPressed by remember { mutableStateOf(false) }

            // Halo scale ratios
            val haloScale1 = if (isBeingPressed && isRadioOn) 1.28f else 1.22f
            val haloScale2 = if (isBeingPressed && isRadioOn) 1.15f else 1.10f
            
            val halo1Size = (145 * haloScale1).dp
            val halo2Size = (145 * haloScale2).dp

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(240.dp)) {
                // Outermost halo ring (orange-500 @ 5%)
                Box(
                    modifier = Modifier
                        .size(halo1Size)
                        .clip(CircleShape)
                        .background(VibOrangePrimary.copy(alpha = 0.05f))
                )
                
                // Secondary halo ring (orange-500 @ 10%)
                Box(
                    modifier = Modifier
                        .size(halo2Size)
                        .clip(CircleShape)
                        .background(VibOrangePrimary.copy(alpha = 0.10f))
                )

                // The Vibrant Orange PTT Button
                Box(
                    modifier = Modifier
                        .size(145.dp)
                        .shadow(
                            elevation = if (isBeingPressed) 8.dp else 20.dp,
                            shape = CircleShape,
                            spotColor = VibOrangePrimary.copy(alpha = 0.8f)
                        )
                        .background(
                            brush = Brush.radialGradient(
                                colors = if (isBeingPressed && isRadioOn) {
                                    listOf(VibOrangeDark, Color(0xFFC2410C))
                                } else {
                                    listOf(VibOrangePrimary, VibOrangeDark)
                                }
                            ),
                            shape = CircleShape
                        )
                        .border(
                            width = 6.dp,
                            color = VibOrangeLight,
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                        .testTag("ptt_button")
                        .pointerInput(isRadioOn) {
                            if (!isRadioOn) return@pointerInput
                            detectTapGestures(
                                onPress = {
                                    if (!micPermissionGranted) {
                                        requestMicPermission()
                                        return@detectTapGestures
                                    }
                                    isBeingPressed = true
                                    viewModel.startTransmitting()
                                    tryAwaitRelease()
                                    isBeingPressed = false
                                    viewModel.stopTransmitting()
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "PTT",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 32.sp,
                            letterSpacing = (-1).sp
                        )
                        Text(
                            text = "PUSH TO TALK",
                            color = Color.White.copy(alpha = 0.85f),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            letterSpacing = 1.5.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // SYSTEM OVERRIDE SECTION (Mic info & Keyboard Input Field styled inside white/peach rounded panel)
        if (isRadioOn) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VibWhite, RoundedCornerShape(20.dp))
                    .border(1.dp, VibOrangeSoftBorder, RoundedCornerShape(20.dp))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VibOrangeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Mic indicator icon",
                            tint = VibOrangeDark,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (micPermissionGranted) "Mute Mic (Override)" else "Mic Permission Required",
                            color = VibSlate800,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Or type custom text message logs underneath",
                            color = VibSlate400,
                            fontSize = 8.5.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { viewModel.setInputText(it) },
                        placeholder = {
                            Text(
                                "Type text stream override...",
                                color = VibSlate400,
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("keyboard_text_input"),
                        textStyle = TextStyle(
                            color = VibSlate800,
                            fontSize = 11.sp
                        ),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFFFF9F8),
                            unfocusedContainerColor = Color(0xFFFFF9F8),
                            focusedBorderColor = VibOrangePrimary.copy(alpha = 0.5f),
                            unfocusedBorderColor = VibOrangeSoftBorder
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { viewModel.transmitText() })
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = { viewModel.transmitText() },
                        modifier = Modifier
                            .size(36.dp)
                            .background(VibOrangePrimary, RoundedCornerShape(8.dp))
                            .testTag("send_text_button"),
                        enabled = inputText.isNotBlank()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Send Text Stream",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            // Power closed warning
            Text(
                text = "SYSTEM DISCONNECTED - ENABLE POWER IN UPPER RIG TO BEGIN",
                color = VibSlate400,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(8.dp)
            )
        }
    }
}

/**
 * Animated Canvas wave rendering for retro PTT oscilloscope visual details.
 */
@Composable
fun RadioWaveformVisualizer(radioState: RadioState) {
    val phaseAnim = rememberInfiniteTransition(label = "").animateFloat(
        initialValue = 0f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(
            animation = tween(150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OscillatorPhase"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .border(1.dp, VibOrangeSoftBorder, RoundedCornerShape(8.dp))
            .background(Color(0xFFFFFAF8))
            .clip(RoundedCornerShape(8.dp))
    ) {
        val width = size.width
        val height = size.height
        val midY = height / 2f
        val points = 120
        val step = width / points
        val path = Path()

        path.moveTo(0f, midY)

        val multiplier = when (radioState) {
            RadioState.OFF -> 0f
            RadioState.STANDBY -> 1.5f // quiet buzz
            RadioState.TRANSMITTING -> 9f // deep active waves
            RadioState.RECEIVING -> 6.5f // speech static wave
        }

        for (i in 0..points) {
            val progress = i.toFloat() / points
            val x = i * step
            val angle = progress * 6f * Math.PI + phaseAnim.value
            val offsetVal = sin(angle) * multiplier + (sin(angle * 2.5) * (multiplier * 0.4f))
            
            val jitter = if (radioState == RadioState.RECEIVING || radioState == RadioState.STANDBY) {
                Random.nextDouble(-1.2, 1.2).toFloat() * (multiplier * 0.25f)
            } else 0f

            path.lineTo(x, midY + offsetVal.toFloat() + jitter)
        }

        drawPath(
            path = path,
            color = if (radioState == RadioState.TRANSMITTING) Color.Red else VibOrangePrimary,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

/**
 * Lists available online/offline radio transceiver frequencies & operators.
 */
@Composable
fun ColumnScope.ContactsListSection(
    contacts: List<Contact>,
    selectedContact: Contact?,
    isRadioOn: Boolean,
    onContactSelected: (Contact) -> Unit
) {
    if (contacts.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = VibOrangePrimary)
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(contacts) { contact ->
            val isSelected = selectedContact?.id == contact.id
            
            val avatarBgColor = when (contact.avatarSeed) {
                "alpha_green" -> Color(0xFFDCFCE7) // green-100
                "sierra_yellow" -> Color(0xFFFEF3C7) // amber-100
                "repeater_gray" -> Color(0xFFF1F5F9) // slate-100
                "alien_purple" -> Color(0xFFF3E8FF) // purple-100
                else -> Color(0xFFE0F2FE) // sky-100
            }

            val avatarIconColor = when (contact.avatarSeed) {
                "alpha_green" -> Color(0xFF16A34A)
                "sierra_yellow" -> Color(0xFFD97706)
                "repeater_gray" -> Color(0xFF475569)
                "alien_purple" -> Color(0xFF9333EA)
                else -> Color(0xFF0284C7)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = when {
                            !isRadioOn -> Color.Transparent
                            isSelected -> VibOrangeBg.copy(alpha = 0.5f)
                            else -> VibWhite
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSelected && isRadioOn) VibOrangePrimary else VibOrangeSoftBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable(enabled = isRadioOn) { onContactSelected(contact) }
                    .padding(10.dp)
                    .testTag("contact_item_${contact.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tactical pastel-styled squircle avatar blocks
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(avatarBgColor)
                        .border(1.dp, avatarIconColor.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (contact.personalityType == "ALIEN") Icons.Default.Language else Icons.Default.Podcasts,
                        contentDescription = "Avatar connection type indicator",
                        tint = avatarIconColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = contact.name,
                            color = if (isSelected && isRadioOn) VibOrangeDark else VibSlate800,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = contact.frequency,
                            color = VibOrangeDark,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = contact.description,
                        color = VibSlate500,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Historical logs displayed like a beautiful, modern high-contrast feed on a warm board.
 */
@Composable
fun ColumnScope.TransmissionLogSection(
    transmissions: List<Transmission>,
    isRadioOn: Boolean,
    onPlayWord: (Transmission) -> Unit,
    onClearHistory: () -> Unit
) {
    if (transmissions.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = "No logs recorded indicator",
                    tint = VibSlate400,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "AIRWAVES CLEAN\nNO ACTIVE LOGGED DATA RECVD",
                    color = VibSlate400,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onClearHistory,
                colors = ButtonDefaults.textButtonColors(contentColor = VibOrangePrimary),
                enabled = isRadioOn
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Wipe logs",
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("CLEAR LOGS", fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(transmissions) { log ->
                val timeStr = remember(log.timestamp) {
                    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    sdf.format(Date(log.timestamp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = if (log.isTx) Color(0xFFFFF7F5) else Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = if (log.isTx) VibOrangeSoftBorder else Color(0xFFE2E8F0),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (log.isTx) "TX [USER]" else "RX [OPERATOR]",
                                color = if (log.isTx) VibOrangeDark else Color(0xFF1E3A8A),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "TIME: $timeStr",
                                color = VibSlate500, // we will use clean VibSlate500
                                fontSize = 8.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = log.text,
                            color = VibSlate800,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Play audio replay if TX and has audio
                    if (log.isTx && log.audioPath != null) {
                        IconButton(
                            onClick = { onPlayWord(log) },
                            modifier = Modifier
                                .size(28.dp)
                                .background(VibOrangeBg, CircleShape),
                            enabled = isRadioOn
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play voice recording Replay",
                                tint = VibOrangeDark,
                                modifier = Modifier.size(16.dp)
                              )
                        }
                    }
                }
            }
        }
    }
}
