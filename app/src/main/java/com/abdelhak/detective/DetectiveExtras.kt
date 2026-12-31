package com.abdelhak.detective

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

private val EGold = Color(0xFFF5B942)
private val ECrimson = Color(0xFFFF3B5C)
private val EEmerald = Color(0xFF10D98D)
private val ECyan = Color(0xFF38BDF8)
private val EPurple = Color(0xFFA78BFA)
private val ECard = Color(0xFF121822)
private val EAsh = Color(0xFF9CA3AF)

data class CharacterVoice(val pitch: Float, val rate: Float, val geminiVoice: String)

object VoiceProfiles {
    private val MALE_GEMINI_VOICES = mapOf(
        "karim" to "Orus",
        "rachid" to "Fenrir",
        "m3" to "Puck",
        "m4" to "Charon",
        "m5" to "Fenrir",
        "m6" to "Orus",
        "m7" to "Charon",
        "m8" to "Puck"
    )
    private val FEMALE_GEMINI_VOICES = mapOf(
        "salma" to "Aoede",
        "nadia" to "Kore",
        "f3" to "Leda",
        "f4" to "Aoede",
        "f5" to "Zephyr",
        "f6" to "Kore",
        "f7" to "Leda",
        "f8" to "Zephyr"
    )

    fun forSuspect(portraitKey: String, isFemale: Boolean): CharacterVoice {
        val k = portraitKey.lowercase()
        return if (isFemale) {
            val v = FEMALE_GEMINI_VOICES[k] ?: "Aoede"
            val p = when (k) {
                "f6" -> 1.15f
                "f5" -> 1.28f
                else -> 1.23f
            }
            val r = when (k) {
                "f6" -> 0.94f
                "f5" -> 1.05f
                else -> 1.00f
            }
            CharacterVoice(pitch = p, rate = r, geminiVoice = v)
        } else {
            val v = MALE_GEMINI_VOICES[k] ?: "Orus"
            val p = when (k) {
                "m5", "rachid" -> 0.72f
                "m3" -> 0.88f
                else -> 0.80f
            }
            val r = when (k) {
                "m5", "rachid" -> 0.89f
                "m3" -> 1.02f
                else -> 0.95f
            }
            CharacterVoice(pitch = p, rate = r, geminiVoice = v)
        }
    }

    fun applyGenderVoice(
        tts: TextToSpeech,
        portraitKey: String,
        isFemale: Boolean,
        emotion: SuspectEmotion,
        dialect: DialectMode
    ) {
        val base = forSuspect(portraitKey, isFemale)
        runCatching {
            val allArabic = tts.voices?.filter { v ->
                v.locale?.language?.equals("ar", ignoreCase = true) == true &&
                    !v.isNetworkConnectionRequired
            } ?: emptyList()

            val targetLocale = Locale.forLanguageTag(if (dialect == DialectMode.DARIJA) "ar-DZ" else "ar-SA")
            val femaleExact = listOf("female", "woman", "sara", "hoda", "salma", "fatima", "leila", "ar-xa-x-arc", "ar-xa-x-ard", "ar-xa-x-are", "ar-xa-x-arw")
            val maleExact = listOf("male", "man", "tarik", "maged", "naayf", "hamed", "omar", "ar-xa-x-arz", "ar-xa-x-arx", "ar-xa-x-arb")

            val genderMatches = allArabic.filter { v ->
                val n = v.name.lowercase()
                val f = v.features?.joinToString(",")?.lowercase() ?: ""
                val hasFemale = femaleExact.any { n.contains(it) || f.contains(it) } || n.endsWith("-f") || n.contains("_f_")
                val hasMale = maleExact.any { n.contains(it) || f.contains(it) } || n.endsWith("-m") || n.contains("_m_")
                if (isFemale) hasFemale && !hasMale else hasMale && !hasFemale
            }

            val chosen = genderMatches.firstOrNull { it.locale == targetLocale }
                ?: genderMatches.firstOrNull()
                ?: allArabic.firstOrNull { it.locale == targetLocale }
                ?: allArabic.firstOrNull()

            if (chosen != null) {
                tts.voice = chosen
            } else {
                tts.language = targetLocale
            }
        }
        // Strict pitch guardrails so fallback Android TTS never mixes male and female ranges
        val rawPitch = base.pitch + emotion.pitchDelta
        val finalPitch = if (isFemale) {
            rawPitch.coerceIn(1.16f, 1.42f)
        } else {
            rawPitch.coerceIn(0.68f, 0.90f)
        }
        val finalRate = (base.rate + emotion.rateDelta).coerceIn(0.80f, 1.22f)
        tts.setPitch(finalPitch)
        tts.setSpeechRate(finalRate)
    }
}

object GeminiNeuralVoicePlayer {
    @Volatile
    private var mediaPlayer: MediaPlayer? = null

    private val TTS_MODELS = listOf(
        "gemini-2.5-flash-preview-tts",
        "gemini-2.0-flash-preview-tts",
        "gemini-2.5-pro-preview-tts"
    )

    fun stop() {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        mediaPlayer = null
    }

    suspend fun trySpeak(
        ctx: Context,
        apiKey: String,
        text: String,
        voiceName: String,
        emotion: SuspectEmotion,
        dialect: DialectMode,
        onComplete: () -> Unit
    ): Boolean {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank() || text.isBlank()) return false

        val wavFile = withContext(Dispatchers.IO) {
            fetchWavFile(ctx, cleanKey, text, voiceName, emotion, dialect)
        } ?: return false

        return withContext(Dispatchers.Main) {
            try {
                stop()
                val mp = MediaPlayer()
                mediaPlayer = mp
                mp.setDataSource(wavFile.absolutePath)
                mp.setOnCompletionListener {
                    runCatching { it.release() }
                    if (mediaPlayer === it) mediaPlayer = null
                    runCatching { wavFile.delete() }
                    onComplete()
                }
                mp.setOnErrorListener { player, _, _ ->
                    runCatching { player.release() }
                    if (mediaPlayer === player) mediaPlayer = null
                    runCatching { wavFile.delete() }
                    onComplete()
                    true
                }
                mp.prepare()
                mp.start()
                true
            } catch (_: Exception) {
                runCatching { wavFile.delete() }
                false
            }
        }
    }

    private fun fetchWavFile(
        ctx: Context,
        apiKey: String,
        text: String,
        voiceName: String,
        emotion: SuspectEmotion,
        dialect: DialectMode
    ): File? {
        val accent = if (dialect == DialectMode.DARIJA) "بالدارجة الجزائرية الطبيعية" else "بالعربية الفصحى السلسة"
        val prompt = "انطق العبارة التالية فقط بدون أي إضافات، $accent و${emotion.voiceDirection}:\n$text"
        for (model in TTS_MODELS) {
            val res = callTtsModel(ctx, apiKey, model, prompt, voiceName)
            if (res != null) return res
        }
        return null
    }

    private fun callTtsModel(ctx: Context, apiKey: String, model: String, prompt: String, voiceName: String): File? {
        return try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4500
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val payload = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                ))
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().put("AUDIO"))
                    put("speechConfig", JSONObject().apply {
                        put("voiceConfig", JSONObject().apply {
                            put("prebuiltVoiceConfig", JSONObject().put("voiceName", voiceName))
                        })
                    })
                })
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return null
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val part = JSONObject(body)
                .optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
            val inlineData = part?.optJSONObject("inlineData") ?: return null
            val b64 = inlineData.optString("data", "")
            val mime = inlineData.optString("mimeType", "audio/L16;rate=24000")
            if (b64.isBlank()) return null

            val rawBytes = Base64.decode(b64, Base64.DEFAULT)
            val outFile = File.createTempFile("dz_voice_", ".wav", ctx.cacheDir)
            if (mime.contains("wav", ignoreCase = true)) {
                FileOutputStream(outFile).use { it.write(rawBytes) }
            } else {
                val sampleRate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000
                writePcmAsWav(outFile, rawBytes, sampleRate, channels = 1, bitsPerSample = 16)
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    private fun writePcmAsWav(outFile: File, pcm: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcm.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort())
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcm.size)
        }.array()
        FileOutputStream(outFile).use {
            it.write(header)
            it.write(pcm)
        }
    }
}

object DetectiveSfx {
    private fun playTone(tone: Int, durationMs: Int, volume: Int = 55) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, volume)
            tg.startTone(tone, durationMs)
            Thread {
                runCatching { Thread.sleep(durationMs.toLong() + 60L) }
                runCatching { tg.release() }
            }.start()
        }
    }

    fun clueChime(enabled: Boolean) {
        if (enabled) playTone(ToneGenerator.TONE_PROP_BEEP2, 180, 50)
    }

    fun lawyerObjection(enabled: Boolean) {
        if (enabled) playTone(ToneGenerator.TONE_SUP_ERROR, 260, 65)
    }

    fun lieAlert(enabled: Boolean) {
        if (enabled) playTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 220, 60)
    }

    fun confessionFanfare(enabled: Boolean) {
        if (enabled) playTone(ToneGenerator.TONE_PROP_ACK, 420, 68)
    }

    fun verdictWin(enabled: Boolean) {
        if (enabled) playTone(ToneGenerator.TONE_PROP_ACK, 300, 60)
    }

    fun verdictLose(enabled: Boolean) {
        if (enabled) playTone(ToneGenerator.TONE_SUP_BUSY, 320, 55)
    }

    fun phoneRing(enabled: Boolean) {
        if (enabled) playTone(ToneGenerator.TONE_SUP_RINGTONE, 520, 62)
    }
}

@Composable
fun SmartHintsDialog(
    suspectName: String,
    hintPack: SmartHintPack?,
    loading: Boolean,
    hintCost: Int,
    onRefresh: () -> Unit,
    onSendQuestion: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f).windowInsetsPadding(WindowInsets.systemBars).imePadding()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF0B1018))
                .border(1.2.dp, EGold.copy(0.75f), RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("💡 غرفة التلميحات الذكية AI", color = EGold, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp)
                    Text("مساعد تكتيكي للضغط على $suspectName حتى يعترف", color = EAsh, fontSize = 10.5.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White)
                }
            }

            if (loading) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(color = EGold, strokeWidth = 2.5.dp)
                        Text("الذكاء الاصطناعي يحلّل آخر إجابات $suspectName...", color = EAsh, fontSize = 11.5.sp)
                    }
                }
            } else if (hintPack != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (hintPack.fromAi) EEmerald.copy(0.18f) else ECyan.copy(0.18f))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            if (hintPack.fromAi) "⚡ تحليل حي بالذكاء الاصطناعي" else "📡 تحليل تكتيكي ذكي",
                            color = if (hintPack.fromAi) EEmerald else ECyan,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                HintCard("🧭 1. تلميح خفيف", hintPack.softTip, ECyan)
                HintCard("🚨 2. نقطة التناقض", hintPack.contradictionSpot, ECrimson)
                HintCard("♟️ 3. استراتيجية الضغط", hintPack.pressureStrategy, EPurple)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(EGold.copy(0.12f))
                        .border(1.dp, EGold.copy(0.6f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("🎯 4. سؤال محرج جاهز (اضغط لإرساله فوراً):", color = EGold, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    Text("«${hintPack.suggestedQuestion}»", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Button(
                        onClick = { onSendQuestion(hintPack.suggestedQuestion) },
                        colors = ButtonDefaults.buttonColors(containerColor = EGold, contentColor = Color(0xFF0A0D12)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("⚡ أرسل هذا السؤال الآن للضغط عليه", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }

            OutlinedButton(
                onClick = onRefresh,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(EGold.copy(0.6f)))
            ) {
                Text(
                    if (hintCost > 0) "🔄 تلميحات جديدة بزاوية مختلفة ($hintCost 💎)" else "🔄 تلميحات جديدة بزاوية مختلفة (مجاناً)",
                    color = EGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
private fun HintCard(title: String, body: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(ECard)
            .border(0.9.dp, accent.copy(0.55f), RoundedCornerShape(13.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(title, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
        Text(body, color = Color(0xFFE5E7EB), fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
fun EvidenceBoardDialog(
    crimeCase: CrimeCase,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f).windowInsetsPadding(WindowInsets.systemBars).imePadding()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0C1119))
                .border(1.dp, EGold.copy(0.6f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("🗂 لوحة الأدلة المترابطة (${crimeCase.clues.size})", color = EGold, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text("اربط كل دليل بالمشتبه به المناسب قبل توجيه الاتهام", color = EAsh, fontSize = 10.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White)
                }
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(crimeCase.suspects, key = { "bd_${it.id}" }) { s ->
                    val linked = crimeCase.clues.filter { it.exposesSuspectId == s.id }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ECard)
                            .border(
                                0.9.dp,
                                if (linked.isNotEmpty()) ECrimson.copy(0.65f) else EEmerald.copy(0.35f),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${s.gender.emoji} ${s.name} · ${s.role}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                            Text(
                                if (linked.isNotEmpty()) "${linked.size} دليل مرتبط" else "لا توجد صلة مباشرة",
                                color = if (linked.isNotEmpty()) ECrimson else EEmerald,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text("الإفادة: ${s.alibi}", color = EAsh, fontSize = 10.5.sp)
                        linked.forEach { cl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (cl.isAiGenerated) EPurple.copy(0.18f) else ECrimson.copy(0.14f))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${if (cl.isAiGenerated) "✨" else "🔗"} ${cl.title}: ${cl.detail}",
                                    color = if (cl.isAiGenerated) Color(0xFFEDE9FE) else EGold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveStatsDialog(
    played: Int,
    won: Int,
    rate: Int,
    entries: List<ArchiveEntry>,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f).windowInsetsPadding(WindowInsets.systemBars).imePadding()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0C1119))
                .border(1.dp, ECyan.copy(0.6f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📊 أرشيف التحقيقات والإحصائيات", color = ECyan, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatPill("القضايا", "$played", Color.White, Modifier.weight(1f))
                StatPill("الناجحة", "$won", EEmerald, Modifier.weight(1f))
                StatPill("النسبة", "$rate%", EGold, Modifier.weight(1f))
            }
            if (entries.isEmpty()) {
                Text("لم تُسجّل قضايا مكتملة بعد. ابدأ أول تحقيق الآن!", color = EAsh, fontSize = 11.5.sp)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(entries) { e ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ECard)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.caseTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text("${e.roleLabel} · ${e.durationSec} ثانية", color = EAsh, fontSize = 10.sp)
                            }
                            Text(
                                if (e.won) "✓ ${"⭐".repeat(e.stars)}" else "✗ خطأ",
                                color = if (e.won) EEmerald else ECrimson,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ECard)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        Text(label, color = EAsh, fontSize = 10.sp)
    }
}
