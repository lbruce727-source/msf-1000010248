package com.abdelhak.detective

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val PGold = Color(0xFFF5B942)
private val PCrimson = Color(0xFFFF3B5C)
private val PEmerald = Color(0xFF10D98D)
private val PCard = Color(0xFF1A140F)
private val PPaper = Color(0xFFECE2CE)
private val PAsh = Color(0xFFB5A996)

private data class CallBubble(val fromOfficer: Boolean, val text: String, val emotion: SuspectEmotion? = null)

@Composable
fun IncomingPoliceCallDialog(
    wilaya: AlgerianWilaya,
    detectiveName: String,
    dialect: DialectMode,
    onDecline: () -> Unit,
    onAcceptCase: (CrimeCase) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiKey = remember { GameStore.getGeminiKey(ctx) }
    val sfxEnabled = remember { GameStore.isSfxEnabled(ctx) }
    val aiVoiceEnabled = remember { GameStore.isAiVoiceEnabled(ctx) }
    val ttsEnabled = remember { GameStore.isTtsEnabled(ctx) }

    var connected by remember { mutableStateOf(false) }
    var callSeconds by remember { mutableIntStateOf(0) }
    var loadingOpening by remember { mutableStateOf(false) }
    var thinking by remember { mutableStateOf(false) }
    var accepting by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }

    var briefing by remember { mutableStateOf<PoliceCallBriefing?>(null) }
    var currentEmotion by remember { mutableStateOf(SuspectEmotion.NERVOUS) }
    val messages = remember { mutableStateListOf<CallBubble>() }
    val listState = rememberLazyListState()

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var inst: TextToSpeech? = null
        inst = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
            }
        }
        inst
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(ctx)) SpeechRecognizer.createSpeechRecognizer(ctx) else null
    }

    fun speakOfficer(text: String, emotion: SuspectEmotion) {
        if (!aiVoiceEnabled && !ttsEnabled) return
        scope.launch {
            isSpeaking = true
            val playedNeural = if (aiVoiceEnabled && apiKey.isNotBlank()) {
                GeminiNeuralVoicePlayer.trySpeak(
                    ctx = ctx,
                    apiKey = apiKey,
                    text = text,
                    voiceName = "Orus",
                    emotion = emotion,
                    dialect = dialect,
                    onComplete = { isSpeaking = false }
                )
            } else false

            if (!playedNeural) {
                if (ttsEnabled && ttsReady && tts != null) {
                    VoiceProfiles.applyGenderVoice(tts, "karim", isFemale = false, emotion = emotion, dialect = dialect)
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "call_${System.currentTimeMillis()}")
                }
                delay(1800)
                isSpeaking = false
            }
        }
    }

    fun sendReply(userText: String) {
        val clean = userText.trim()
        if (clean.isBlank() || thinking || accepting) return
        val b = briefing ?: return
        inputText = ""
        messages.add(CallBubble(fromOfficer = false, text = clean))
        thinking = true
        scope.launch {
            val hist = messages.map { (if (it.fromOfficer) "الضابط" else "المحقق") to it.text }
            val (reply, emo) = GeminiDetectiveEngine.replyAsPoliceDispatcher(
                apiKey = apiKey,
                wilaya = wilaya,
                detectiveName = detectiveName,
                briefing = b,
                history = hist,
                userMessage = clean,
                dialect = dialect
            )
            currentEmotion = emo
            messages.add(CallBubble(fromOfficer = true, text = reply, emotion = emo))
            thinking = false
            speakOfficer(reply, emo)
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            Toast.makeText(ctx, "اسمح بصلاحية الميكروفون للرد بالصوت على المكالمة.", Toast.LENGTH_SHORT).show()
        }
    }

    fun startVoiceReply() {
        val sr = speechRecognizer
        if (sr == null) {
            Toast.makeText(ctx, "ميزة التعرف الصوتي غير متوفرة على هذا الجهاز.", Toast.LENGTH_SHORT).show()
            return
        }
        val granted = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        GeminiNeuralVoicePlayer.stop()
        isSpeaking = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (dialect == DialectMode.DARIJA) "ar-DZ" else "ar-SA")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        isListening = true
        runCatching { sr.startListening(intent) }.onFailure { isListening = false }
    }

    LaunchedEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) { isListening = false }
            override fun onResults(results: Bundle?) {
                isListening = false
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                if (!heard.isNullOrBlank()) sendReply(heard)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    LaunchedEffect(connected) {
        if (!connected) {
            repeat(8) {
                if (connected) return@LaunchedEffect
                DetectiveSfx.phoneRing(sfxEnabled)
                delay(2400)
            }
        } else {
            loadingOpening = true
            val b = GeminiDetectiveEngine.generatePoliceCallOpening(apiKey, wilaya, detectiveName, dialect)
            briefing = b
            currentEmotion = b.emotion
            messages.add(CallBubble(fromOfficer = true, text = b.openingLine, emotion = b.emotion))
            loadingOpening = false
            speakOfficer(b.openingLine, b.emotion)
            while (true) {
                delay(1000)
                callSeconds++
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            GeminiNeuralVoicePlayer.stop()
            runCatching { tts?.stop(); tts?.shutdown() }
            runCatching { speechRecognizer?.destroy() }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "ringPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )

    BackHandler(enabled = !accepting) {
        GeminiNeuralVoicePlayer.stop()
        onDecline()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF0A0806),
                    0.45f to Color(0xFF1A120B),
                    1f to Color(0xFF090705)
                )
            )
            .clickable(enabled = false) {}
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
            if (!connected) {
                // Phase 1: Full-screen Incoming Call Ringing
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 36.dp)) {
                        Text("مكالمة رسمية واردة...", color = PGold.copy(0.9f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF281C11))
                                .border(1.dp, PGold.copy(0.6f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text("ولاية ${wilaya.formattedCode} · ${wilaya.nameAr}", color = PGold, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(wilaya.stationTitle, color = PPaper, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(6.dp))
                        Text("المستدعى: المحقق $detectiveName", color = PAsh, fontSize = 12.5.sp)
                    }

                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .scale(ringScale)
                                .clip(CircleShape)
                                .background(PGold.copy(0.14f))
                                .border(1.5.dp, PGold.copy(0.45f), CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .size(106.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF241B12))
                                .border(2.5.dp, PGold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            NoirNavIcon("phone", PGold, 44.dp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 28.dp, start = 18.dp, end = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(PCrimson)
                                    .clickable {
                                        GeminiNeuralVoicePlayer.stop()
                                        onDecline()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "رفض", tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("رفض الآن", color = PCrimson, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .scale(if (ringScale > 1.04f) 1.04f else 1f)
                                    .clip(CircleShape)
                                    .background(PEmerald)
                                    .clickable { connected = true },
                                contentAlignment = Alignment.Center
                            ) {
                                NoirNavIcon("phone", Color(0xFF041A12), 32.dp)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("رد على المكالمة", color = PEmerald, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            } else {
                // Phase 2: Connected Two-Way Emotional AI Voice Call
                val mins = (callSeconds / 60).toString().padStart(2, '0')
                val secs = (callSeconds % 60).toString().padStart(2, '0')
                Column(modifier = Modifier.fillMaxSize().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PCard)
                            .border(1.dp, PGold.copy(0.55f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الفرقة الجنائية · ${wilaya.nameAr} (${wilaya.formattedCode})", color = PGold, fontWeight = FontWeight.Black, fontSize = 13.5.sp)
                            Text("خط مشفّر #DZ-${wilaya.formattedCode}", color = PEmerald.copy(0.85f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            Text("متصل · $mins:$secs · ${if (isSpeaking) "يتكلم الآن..." else if (isListening) "أستمع إليك..." else currentEmotion.label}", color = if (isSpeaking || isListening) PEmerald else PAsh, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(currentEmotion.color.copy(0.18f))
                                .border(1.dp, currentEmotion.color.copy(0.7f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(currentEmotion.label, color = currentEmotion.color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Case Preview Card
                    briefing?.let { b ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF211810))
                                .border(1.dp, PGold.copy(0.4f), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Text("ملخص البلاغ: ${b.crimeTitle}", color = PGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("المكان: ${b.locationDetail} · ${b.victimSummary}", color = PPaper.copy(0.9f), fontSize = 10.5.sp)
                        }
                    }

                    // Live Audio Waveform Visualizer
                    val waveTick by pulseTransition.animateFloat(
                        initialValue = 0.25f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                        label = "wave"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF15100B))
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val barCol = if (isListening) PCrimson else if (isSpeaking) PEmerald else PGold.copy(0.35f)
                        repeat(22) { idx ->
                            val mult = if (isSpeaking || isListening) (0.35f + ((idx * 37) % 100) / 150f) * waveTick else 0.22f
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height((4f + mult * 14f).dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(barCol)
                            )
                        }
                    }

                    // Conversation Log
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF100C09))
                            .border(1.dp, Color(0xFF33261A), RoundedCornerShape(14.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (loadingOpening) {
                            item {
                                Text("جاري توصيل الخط الصوتي مع ضابط المناوبة...", color = PAsh, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                            }
                        }
                        items(messages) { msg ->
                            val alignEnd = !msg.fromOfficer
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
                            ) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 290.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (msg.fromOfficer) PPaper else Color(0xFF2A2117))
                                        .border(1.dp, if (msg.fromOfficer) PGold.copy(0.55f) else PEmerald.copy(0.45f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        color = if (msg.fromOfficer) Color(0xFF1C140E) else PPaper,
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                        if (thinking) {
                            item {
                                Text("الضابط يرد الآن...", color = PGold.copy(0.8f), fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }

                    // Quick reply chips
                    val quickChips = if (dialect == DialectMode.DARIJA) {
                        listOf("واش صار بالضبط؟", "شكون الضحية؟", "وين مكان الجريمة؟", "راني جاي، ابعث الملف")
                    } else {
                        listOf("ماذا حدث بالضبط؟", "من هي الضحية؟", "أين موقع الجريمة؟", "أنا قادم، أرسل الملف")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickChips.forEach { q ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF231A12))
                                    .border(1.dp, PGold.copy(0.45f), RoundedCornerShape(16.dp))
                                    .clickable { sendReply(q) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(q, color = PPaper, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Voice + Text Reply Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(if (isListening) PCrimson else PGold)
                                .clickable { startVoiceReply() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (isListening) "■" else "🎙", fontSize = 18.sp)
                        }
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("تكلم أو اكتب ردك للضابط...", fontSize = 11.sp, color = PAsh) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PPaper,
                                unfocusedTextColor = PPaper,
                                focusedBorderColor = PGold,
                                unfocusedBorderColor = Color(0xFF4A3826)
                            )
                        )
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(if (inputText.isNotBlank() && !thinking) Color(0xFF2D2114) else Color(0xFF1D1610))
                                .border(1.dp, if (inputText.isNotBlank() && !thinking) PGold else Color(0xFF4A3826), CircleShape)
                                .clickable(enabled = inputText.isNotBlank() && !thinking) { sendReply(inputText) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = "إرسال", tint = if (inputText.isNotBlank() && !thinking) PGold else PAsh, modifier = Modifier.size(20.dp))
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                GeminiNeuralVoicePlayer.stop()
                                onDecline()
                            },
                            enabled = !accepting,
                            modifier = Modifier.weight(0.38f).height(46.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "إنهاء المكالمة",
                                color = PCrimson,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                val b = briefing ?: return@Button
                                accepting = true
                                GeminiNeuralVoicePlayer.stop()
                                scope.launch {
                                    val newCase = GeminiDetectiveEngine.generateCaseForWilaya(apiKey, wilaya, b, dialect)
                                    accepting = false
                                    onAcceptCase(newCase)
                                }
                            },
                            enabled = briefing != null && !accepting,
                            modifier = Modifier.weight(0.62f).height(46.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PGold, contentColor = Color(0xFF14100D)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                if (accepting) "جاري التجهيز..." else "قبول القضية وفتح الملف",
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
}
