package com.abdelhak.detective

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlin.random.Random

private val OGold = Color(0xFFF5B942)
private val OCrimson = Color(0xFFFF3B5C)
private val OEmerald = Color(0xFF10D98D)
private val OCyan = Color(0xFF38BDF8)
private val OBg = Color(0xFF0A0D13)
private val OCard = Color(0xFF141A24)
private val OAsh = Color(0xFF9CA3AF)

@Composable
fun OwnerPinGateDialog(
    onDismiss: () -> Unit,
    onUnlocked: () -> Unit
) {
    val ctx = LocalContext.current
    var pinInput by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(OCard)
                .border(1.dp, OGold.copy(0.6f), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("🔐 دخول لوحة المالك", color = OGold, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text("أدخل الرقم السري لإدارة كامل اللعبة والخصائص.", color = OAsh, fontSize = 11.sp)
            OutlinedTextField(
                value = pinInput,
                onValueChange = { pinInput = it },
                label = { Text("الرقم السري", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (err.isNotBlank()) Text(err, color = OCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = OGold),
                    onClick = {
                        if (GameStore.verifyOwnerPin(ctx, pinInput)) {
                            GameStore.setOwnerUnlocked(ctx, true)
                            onUnlocked()
                        } else {
                            err = "الرقم السري غير صحيح"
                        }
                    }
                ) {
                    Text("دخول", color = Color(0xFF0A0D12), fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("إلغاء", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun OwnerControlPanelDialog(
    onDismiss: () -> Unit,
    onDataChanged: () -> Unit,
    onTestPoliceCall: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var tabIdx by remember { mutableIntStateOf(0) }
    val tabs = listOf("💎 الموارد", "📁 القضايا", "⚙ الإعدادات", "🔐 الأمان")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OBg)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0xFF23160A), Color(0xFF141A24))))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("👑 لوحة المالك الكاملة", color = OGold, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text("التحكم الكامل بالجواهر والمستويات والقضايا والذكاء الاصطناعي", color = OAsh, fontSize = 10.sp)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tabs.forEachIndexed { idx, label ->
                    val sel = tabIdx == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) OGold.copy(0.24f) else OCard)
                            .border(0.8.dp, if (sel) OGold else Color.White.copy(0.12f), RoundedCornerShape(10.dp))
                            .clickable { tabIdx = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (sel) OGold else Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tabIdx) {
                    0 -> item { OwnerResourcesTab(ctx, onDataChanged) }
                    1 -> item { OwnerCasesTab(ctx, onDataChanged) }
                    2 -> item { OwnerSettingsTab(ctx, onDataChanged, onTestPoliceCall) }
                    3 -> item { OwnerSecurityTab(ctx, onDataChanged) }
                }
            }
        }
    }
}

@Composable
private fun OwnerResourcesTab(ctx: Context, onChanged: () -> Unit) {
    var gems by remember { mutableIntStateOf(GameStore.getGems(ctx)) }
    var level by remember { mutableIntStateOf(GameStore.getLevel(ctx)) }
    var customGems by remember { mutableStateOf(gems.toString()) }
    var customLevel by remember { mutableStateOf(level.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OCard).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("💎 الجواهر الحالية: $gems", color = OGold, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(100, 500, 1000, 5000).forEach { amt ->
                    Button(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = OEmerald),
                        onClick = {
                            gems = GameStore.addGems(ctx, amt)
                            customGems = gems.toString()
                            onChanged()
                        }
                    ) {
                        Text("+$amt", color = Color(0xFF04130D), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customGems,
                    onValueChange = { customGems = it.filter { ch -> ch.isDigit() } },
                    label = { Text("تعيين عدد الجواهر", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = OGold),
                    onClick = {
                        val v = customGems.toIntOrNull() ?: return@Button
                        GameStore.setGems(ctx, v)
                        gems = v
                        onChanged()
                        Toast.makeText(ctx, "تم ضبط الجواهر إلى $v ✅", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("حفظ", color = Color(0xFF0A0D12), fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OCard).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("🏅 المستوى الحالي: $level (${GameStore.rankTitle(level)})", color = OCyan, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customLevel,
                    onValueChange = { customLevel = it.filter { ch -> ch.isDigit() } },
                    label = { Text("تعيين المستوى (1-99)", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = OCyan),
                    onClick = {
                        val l = (customLevel.toIntOrNull() ?: 1).coerceIn(1, 99)
                        GameStore.setLevel(ctx, l)
                        level = l
                        onChanged()
                        Toast.makeText(ctx, "تم ضبط المستوى إلى $l ✅", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("حفظ", color = Color(0xFF04131A), fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OCard).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("⚡ إجراءات سريعة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Button(
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = OEmerald),
                onClick = {
                    GameStore.unlockAllRooms(ctx)
                    onChanged()
                    Toast.makeText(ctx, "تم فتح جميع غرف التحقيق الـ 5 ✅", Toast.LENGTH_SHORT).show()
                }
            ) {
                Text("🔓 فتح جميع غرف التحقيق مجاناً", color = Color(0xFF04130D), fontWeight = FontWeight.ExtraBold)
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    GameStore.resetProgress(ctx)
                    gems = GameStore.getGems(ctx)
                    level = GameStore.getLevel(ctx)
                    customGems = gems.toString()
                    customLevel = level.toString()
                    onChanged()
                    Toast.makeText(ctx, "تم تصفير التقدم إلى البداية", Toast.LENGTH_SHORT).show()
                }
            ) {
                Text("🗑 تصفير التقدم والمستوى", color = OCrimson, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OwnerCasesTab(ctx: Context, onChanged: () -> Unit) {
    var customCases by remember { mutableStateOf(GameStore.loadCustomCases(ctx)) }
    var title by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("الجزائر العاصمة") }
    var summary by remember { mutableStateOf("") }
    var motive by remember { mutableStateOf("") }
    var clueDetail by remember { mutableStateOf("") }
    var culpritName by remember { mutableStateOf("كريم بن علي") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OCard).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("➕ إضافة قضية جديدة من المالك", color = OGold, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان القضية", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("المدينة", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("ملخص الجريمة", fontSize = 11.sp) }, maxLines = 3, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = motive, onValueChange = { motive = it }, label = { Text("الدافع", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = clueDetail, onValueChange = { clueDetail = it }, label = { Text("الدليل الرئيسي", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = culpritName, onValueChange = { culpritName = it }, label = { Text("اسم الفاعل", fontSize = 11.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = OGold),
                onClick = {
                    if (title.isBlank() || summary.isBlank()) {
                        Toast.makeText(ctx, "أدخل عنوان القضية وملخصها", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val suspects = listOf(
                        Suspect("cs0", culpritName.ifBlank { "كريم" }, 40, "المشتبه الرئيسي", "karim", "يدعي أنه كان في المنزل.", "يملك الدافع الحقيقي.", "الأستاذ فاروق", isCulprit = true, baseStress = 36),
                        Suspect("cs1", "سلمى قاسي", 34, "شاهدة", "salma", "كانت في المكتب.", "سمعت حركة غريبة.", "الأستاذة مريم", isCulprit = false, baseStress = 18),
                        Suspect("cs2", "رشيد منصوري", 55, "حارس", "rachid", "عند المدخل.", "غفا لدقائق.", "الأستاذ سمير", isCulprit = false, baseStress = 24),
                        Suspect("cs3", "نادية بوعلام", 29, "محاسِبة", "nadia", "في الطابق العلوي.", "تخشى الإبلاغ.", "الأستاذ ياسين", isCulprit = false, baseStress = 22)
                    )
                    val nc = CrimeCase(
                        id = "owner_${System.currentTimeMillis()}",
                        title = title.trim(),
                        city = city.trim().ifBlank { "الجزائر" },
                        difficulty = "خاصة",
                        summary = summary.trim(),
                        victim = "ضحية القضية",
                        timeWindow = "المساء",
                        motive = motive.trim().ifBlank { "غير محدد" },
                        solution = "الفاعل هو ${culpritName.ifBlank { "كريم" }}. ${motive.trim()}",
                        clues = listOf(CaseClue("cl_main", "الدليل الرئيسي", clueDetail.trim().ifBlank { "دليل يكشف تناقض الفاعل." }, "cs0")),
                        suspects = suspects,
                        rewardGems = 80,
                        rewardXp = 220,
                        isCustomOwner = true
                    )
                    GameStore.addCustomCase(ctx, nc)
                    customCases = GameStore.loadCustomCases(ctx)
                    title = ""; summary = ""; motive = ""; clueDetail = ""
                    onChanged()
                    Toast.makeText(ctx, "تمت إضافة القضية بنجاح ✅", Toast.LENGTH_SHORT).show()
                }
            ) {
                Text("حفظ القضية", color = Color(0xFF0A0D12), fontWeight = FontWeight.ExtraBold)
            }
        }

        Text("القضايا المضافة من المالك (${customCases.size})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        customCases.forEach { c ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(OCard).padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(c.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Text("${c.city} · ${c.difficulty}", color = OAsh, fontSize = 10.sp)
                }
                TextButton(onClick = {
                    GameStore.deleteCustomCase(ctx, c.id)
                    customCases = GameStore.loadCustomCases(ctx)
                    onChanged()
                }) {
                    Text("🗑 حذف", color = OCrimson, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun OwnerSettingsTab(ctx: Context, onChanged: () -> Unit, onTestPoliceCall: () -> Unit) {
    var detectiveName by remember { mutableStateOf(GameStore.getDetectiveName(ctx)) }
    var callMode by remember { mutableStateOf(GameStore.getCallMode(ctx)) }
    var callCadence by remember { mutableIntStateOf(GameStore.getCallCadence(ctx)) }
    var callWilayaCode by remember { mutableIntStateOf(GameStore.getCallWilayaCode(ctx)) }
    val scope = rememberCoroutineScope()
    var dialect by remember { mutableStateOf(GameStore.getDialect(ctx)) }
    var tts by remember { mutableStateOf(GameStore.isTtsEnabled(ctx)) }
    var sfx by remember { mutableStateOf(GameStore.isSfxEnabled(ctx)) }
    var aiVoice by remember { mutableStateOf(GameStore.isAiVoiceEnabled(ctx)) }
    var fastMode by remember { mutableStateOf(GameStore.isFastMode(ctx)) }
    var silenceSec by remember { mutableStateOf(GameStore.getSilenceTimeoutMs(ctx) / 1000f) }
    var micManual by remember { mutableStateOf(GameStore.isMicManualSend(ctx)) }
    var preferredModel by remember { mutableStateOf(GameStore.getPreferredModel(ctx)) }
    var darijaLvl by remember { mutableIntStateOf(GameStore.getDarijaLevel(ctx)) }
    var labCost by remember { mutableStateOf(GameStore.getLabCost(ctx).toString()) }
    var counterCost by remember { mutableStateOf(GameStore.getCounterEvCost(ctx).toString()) }
    var repPct by remember { mutableStateOf(GameStore.getReputation(ctx).toString()) }
    var freeTest by remember { mutableStateOf(GameStore.isFreeTestMode(ctx)) }
    var revealCulprit by remember { mutableStateOf(GameStore.isOwnerRevealCulprit(ctx)) }
    var showLie by remember { mutableStateOf(GameStore.isShowLieDetector(ctx)) }
    var showWhisp by remember { mutableStateOf(GameStore.isShowWhisper(ctx)) }
    var ambience by remember { mutableStateOf(GameStore.isAmbienceEnabled(ctx)) }
    var hardcore by remember { mutableStateOf(GameStore.isHardcoreNoHints(ctx)) }
    var testingKey by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf("") }
    var hintCost by remember { mutableStateOf(GameStore.getHintCost(ctx).toString()) }
    var aiCaseCost by remember { mutableStateOf(GameStore.getAiCaseCost(ctx).toString()) }
    var maxQ by remember { mutableStateOf(GameStore.getMaxQuestions(ctx).toString()) }
    var lawyerObj by remember { mutableStateOf(GameStore.getLawyerObjections(ctx).toString()) }
    var geminiKey by remember { mutableStateOf(GameStore.getGeminiKey(ctx)) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var firebaseId by remember { mutableStateOf(GameStore.getFirebaseProjectId(ctx)) }

    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OCard).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("⚙ إعدادات اللعبة والذكاء الاصطناعي", color = OCyan, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DialectMode.values().forEach { d ->
                val sel = dialect == d
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) OEmerald.copy(0.24f) else Color.White.copy(0.06f))
                        .border(0.8.dp, if (sel) OEmerald else Color.White.copy(0.14f), RoundedCornerShape(10.dp))
                        .clickable { dialect = d }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(d.label, color = if (sel) OEmerald else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("تشغيل صوت الردود (TTS)", color = Color.White, fontSize = 12.sp)
            Switch(checked = tts, onCheckedChange = { tts = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("مؤثرات صوتية (SFX)", color = Color.White, fontSize = 12.sp)
            Switch(checked = sfx, onCheckedChange = { sfx = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("🎙️ صوت AI الطبيعي بالمشاعر", color = OGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("يميز صوت الرجل والمرأة تلقائياً", color = OAsh, fontSize = 9.5.sp)
            }
            Switch(checked = aiVoice, onCheckedChange = { aiVoice = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("⚡ وضع لايف سريع (1-2 ثانية)", color = OEmerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("يستعمل flash-lite لردود أسرع", color = OAsh, fontSize = 9.5.sp)
            }
            Switch(checked = fastMode, onCheckedChange = { fastMode = it })
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("⏱ صبر الميكروفون قبل الإرسال: ${String.format("%.1f", silenceSec)} ثانية", color = Color.White, fontSize = 11.5.sp)
            Slider(
                value = silenceSec,
                onValueChange = { silenceSec = it },
                valueRange = 1.5f..4.5f,
                colors = SliderDefaults.colors(thumbColor = OGold, activeTrackColor = OGold)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("الميكروفون: لا يُرسل إلا بزر انتهيت", color = OEmerald, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text("يمنع قطع الكلام على هواتف OPPO", color = OAsh, fontSize = 9.5.sp)
            }
            Switch(checked = micManual, onCheckedChange = { micManual = it })
        }
        Text("قوة الدارجة الجزائرية:", color = OGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "خفيفة", 2 to "يومية", 3 to "شعبية").forEach { (lv, lbl) ->
                val sel = darijaLvl == lv
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (sel) OGold.copy(0.24f) else Color.White.copy(0.06f))
                        .border(0.8.dp, if (sel) OGold else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                        .clickable { darijaLvl = lv }.padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) { Text(lbl, color = if (sel) OGold else Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Text("النموذج الأساسي (Model):", color = OCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("gemini-3.5-flash-lite" to "lite سريع", "gemini-3.5-flash" to "3.5 flash", "gemini-3.8-flash" to "3.8 عميق").forEach { (mId, lbl) ->
                val sel = preferredModel == mId
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (sel) OCyan.copy(0.24f) else Color.White.copy(0.06f))
                        .border(0.8.dp, if (sel) OCyan else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                        .clickable { preferredModel = mId }.padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) { Text(lbl, color = if (sel) OCyan else Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = hintCost, onValueChange = { hintCost = it.filter { c -> c.isDigit() } }, label = { Text("تكلفة التلميح", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = aiCaseCost, onValueChange = { aiCaseCost = it.filter { c -> c.isDigit() } }, label = { Text("قضية AI", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = labCost, onValueChange = { labCost = it.filter { c -> c.isDigit() } }, label = { Text("فحص المختبر", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = counterCost, onValueChange = { counterCost = it.filter { c -> c.isDigit() } }, label = { Text("دليل مضاد", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = repPct, onValueChange = { repPct = it.filter { c -> c.isDigit() } }, label = { Text("نسبة السمعة (0-100%)", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("وضع التجربة المجاني (بدون خصم)", color = Color.White, fontSize = 11.5.sp)
            Switch(checked = freeTest, onCheckedChange = { freeTest = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("كشف الفاعل للمالك (اختبار)", color = OCrimson, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Switch(checked = revealCulprit, onCheckedChange = { revealCulprit = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("إظهار كاشف الكذب", color = Color.White, fontSize = 11.5.sp)
            Switch(checked = showLie, onCheckedChange = { showLie = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("إظهار همس المساعد", color = Color.White, fontSize = 11.5.sp)
            Switch(checked = showWhisp, onCheckedChange = { showWhisp = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("الوضع الصعب (إخفاء التلميحات)", color = Color.White, fontSize = 11.5.sp)
            Switch(checked = hardcore, onCheckedChange = { hardcore = it })
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("أجواء المكتب والمطر الخافتة", color = Color.White, fontSize = 11.5.sp)
            Switch(checked = ambience, onCheckedChange = { ambience = it })
        }
        if (GeminiDetectiveEngine.lastLatencyMs > 0L || GeminiDetectiveEngine.getLastError().isNotBlank()) {
            Text(
                "آخر استجابة: ${GeminiDetectiveEngine.lastLatencyMs}ms ${if (GeminiDetectiveEngine.getLastError().isNotBlank()) "· خطأ: ${GeminiDetectiveEngine.getLastError()}" else ""}",
                color = OAsh,
                fontSize = 9.5.sp
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = maxQ, onValueChange = { maxQ = it.filter { c -> c.isDigit() } }, label = { Text("حد الأسئلة", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = lawyerObj, onValueChange = { lawyerObj = it.filter { c -> c.isDigit() } }, label = { Text("اعتراضات المحامي", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(
            value = geminiKey,
            onValueChange = { geminiKey = it },
            label = { Text("مفتاح Gemini API الشخصي (محلي ومخفي)", fontSize = 10.5.sp) },
            singleLine = true,
            visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Text(
                    if (showGeminiKey) "إخفاء" else "إظهار",
                    color = OGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { showGeminiKey = !showGeminiKey }.padding(horizontal = 8.dp)
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = firebaseId,
            onValueChange = { firebaseId = it },
            label = { Text("Firebase Project ID (لغرف الأونلاين)", fontSize = 10.5.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            enabled = !testingKey,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                testingKey = true
                testResult = "جاري اختبار مفتاح Gemini..."
                scope.launch {
                    val (ok, msg) = GeminiDetectiveEngine.testApiKey(geminiKey)
                    testingKey = false
                    testResult = msg
                    if (ok) GameStore.setGeminiKey(ctx, geminiKey)
                }
            }
        ) {
            Text(if (testingKey) "جاري الاختبار..." else "🧪 اختبار مفتاح Gemini الآن", color = OGold, fontWeight = FontWeight.Bold)
        }
        if (testResult.isNotBlank()) {
            Text(testResult, color = if (testResult.contains("✅")) OEmerald else OCrimson, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
        // ── مكالمات مراكز الشرطة (69 ولاية) ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1E160F))
                .border(1.dp, OGold.copy(0.55f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("مكالمات مراكز الشرطة (69 ولاية)", color = OGold, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
            OutlinedTextField(
                value = detectiveName,
                onValueChange = { detectiveName = it },
                label = { Text("الاسم في الاستدعاء الصوتي", fontSize = 10.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("ترتيب الولايات:", color = OAsh, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("sequential" to "تسلسلي (01 ← 69)", "random" to "عشوائي").forEach { (m, lbl) ->
                    val sel = callMode == m
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (sel) OGold.copy(0.24f) else Color.White.copy(0.06f))
                            .border(0.8.dp, if (sel) OGold else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                            .clickable { callMode = m }.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(lbl, color = if (sel) OGold else Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Text("تواتر الاتصال التلقائي:", color = OAsh, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(1 to "كل قضية", 2 to "كل قضيتين", 3 to "كل 3", 0 to "يدوي فقط").forEach { (v, lbl) ->
                    val sel = callCadence == v
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (sel) OCyan.copy(0.24f) else Color.White.copy(0.06f))
                            .border(0.8.dp, if (sel) OCyan else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                            .clickable { callCadence = v }.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(lbl, color = if (sel) OCyan else Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                }
            }
            val currentWilaya = AlgeriaWilayas.byCode(callWilayaCode)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { callWilayaCode = if (callWilayaCode <= 1) AlgeriaWilayas.ALL.size else callWilayaCode - 1 }) {
                    Text("−", color = OGold, fontWeight = FontWeight.Black)
                }
                Text("القادمة: ${currentWilaya.displayLabel}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                OutlinedButton(onClick = { callWilayaCode = if (callWilayaCode >= AlgeriaWilayas.ALL.size) 1 else callWilayaCode + 1 }) {
                    Text("+", color = OGold, fontWeight = FontWeight.Black)
                }
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    GameStore.setDetectiveName(ctx, detectiveName)
                    GameStore.setCallMode(ctx, callMode)
                    GameStore.setCallCadence(ctx, callCadence)
                    GameStore.setCallWilayaCode(ctx, callWilayaCode)
                    onChanged()
                    onTestPoliceCall()
                }
            ) {
                Text("تجربة مكالمة واردة الآن (${currentWilaya.formattedCode})", color = OEmerald, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
            }
        }


        // ── مزايا المالك الاحترافية (v2.3) ──
        var callTone by remember { mutableStateOf(GameStore.getCallTone(ctx)) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1B1624))
                .border(1.dp, OCyan.copy(0.55f), RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("مزايا المالك المتقدمة (v2.3)", color = OCyan, fontWeight = FontWeight.Black, fontSize = 12.5.sp)
            Text("نبرة ضابط الاتصال:", color = OAsh, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("رسمي", "مستعجل", "سري").forEach { t ->
                    val sel = callTone == t
                    Box(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (sel) OCyan.copy(0.24f) else Color.White.copy(0.06f))
                            .border(0.8.dp, if (sel) OCyan else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                            .clickable { callTone = t; GameStore.setCallTone(ctx, t) }.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(t, color = if (sel) OCyan else Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Text("فحص قفل صوت الجنس (Gemini Voice):", color = OAsh, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val k = GameStore.getGeminiKey(ctx)
                        Toast.makeText(ctx, "جاري فحص صوت رجل (Orus)...", Toast.LENGTH_SHORT).show()
                        scope.launch {
                            val ok = GeminiNeuralVoicePlayer.trySpeak(ctx, k, "أهلاً أيها المحقق، أنا رجل أتكلم بصوت رجالي واضح.", "Orus", SuspectEmotion.CALM, GameStore.getDialect(ctx)) {}
                            if (!ok) Toast.makeText(ctx, "تأكد من مفتاح Gemini والإنترنت", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("صوت رجل", color = OGold, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val k = GameStore.getGeminiKey(ctx)
                        Toast.makeText(ctx, "جاري فحص صوت امرأة (Aoede)...", Toast.LENGTH_SHORT).show()
                        scope.launch {
                            val ok = GeminiNeuralVoicePlayer.trySpeak(ctx, k, "أهلاً أيها المحقق، أنا امرأة أتكلم بصوت نسائي واضح.", "Aoede", SuspectEmotion.CALM, GameStore.getDialect(ctx)) {}
                            if (!ok) Toast.makeText(ctx, "تأكد من مفتاح Gemini والإنترنت", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("صوت امرأة", color = OEmerald, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
            }
            val mugsCount = remember { GameStore.loadMugshots(ctx).size }
            val dispCount = remember { GameStore.getCallDispatchedCount(ctx) }
            Text("الإحصاءات: $mugsCount مدانين في الألبوم · $dispCount استدعاءات رسمية", color = OAsh, fontSize = 10.sp)
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    GameStore.clearMugshots(ctx)
                    onChanged()
                    Toast.makeText(ctx, "تم تصفير ألبوم القبض", Toast.LENGTH_SHORT).show()
                }
            ) { Text("تصفير ألبوم القبض", color = OCrimson, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = OCyan),
            onClick = {
                GameStore.setDialect(ctx, dialect)
                GameStore.setTtsEnabled(ctx, tts)
                GameStore.setSfxEnabled(ctx, sfx)
                GameStore.setAiVoiceEnabled(ctx, aiVoice)
                GameStore.setFastMode(ctx, fastMode)
                GameStore.setSilenceTimeoutMs(ctx, (silenceSec * 1000).toInt())
                GameStore.setMicManualSend(ctx, micManual)
                GameStore.setPreferredModel(ctx, preferredModel)
                GameStore.setDarijaLevel(ctx, darijaLvl)
                GeminiDetectiveEngine.preferredModelOverride = preferredModel
                GeminiDetectiveEngine.darijaLevel = darijaLvl
                GameStore.setLabCost(ctx, labCost.toIntOrNull() ?: 15)
                GameStore.setCounterEvCost(ctx, counterCost.toIntOrNull() ?: 10)
                GameStore.setReputation(ctx, (repPct.toIntOrNull() ?: 50).coerceIn(0, 100))
                GameStore.setFreeTestMode(ctx, freeTest)
                GameStore.setOwnerRevealCulprit(ctx, revealCulprit)
                GameStore.setShowLieDetector(ctx, showLie)
                GameStore.setShowWhisper(ctx, showWhisp)
                GameStore.setHardcoreNoHints(ctx, hardcore)
                GameStore.setAmbienceEnabled(ctx, ambience)
                GameStore.setHintCost(ctx, hintCost.toIntOrNull() ?: 20)
                GameStore.setAiCaseCost(ctx, aiCaseCost.toIntOrNull() ?: 15)
                GameStore.setMaxQuestions(ctx, maxQ.toIntOrNull() ?: 12)
                GameStore.setLawyerObjections(ctx, lawyerObj.toIntOrNull() ?: 3)
                GameStore.setGeminiKey(ctx, geminiKey)
                GameStore.setFirebaseProjectId(ctx, firebaseId)
                GameStore.setDetectiveName(ctx, detectiveName)
                GameStore.setCallMode(ctx, callMode)
                GameStore.setCallCadence(ctx, callCadence)
                GameStore.setCallWilayaCode(ctx, callWilayaCode)
                onChanged()
                Toast.makeText(ctx, "تم حفظ جميع الإعدادات ✅", Toast.LENGTH_SHORT).show()
            }
        ) {
            Text("حفظ الإعدادات", color = Color(0xFF04131A), fontWeight = FontWeight.ExtraBold)
        }
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                GameStore.setOwnerUnlocked(ctx, false)
                Toast.makeText(ctx, "تم قفل لوحة المالك — سيُطلب الرمز في المرة القادمة.", Toast.LENGTH_SHORT).show()
            }
        ) {
            Text("قفل لوحة المالك (طلب الرمز مجدداً)", color = OCrimson, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun OwnerSecurityTab(ctx: Context, onChanged: () -> Unit) {
    var newPin by remember { mutableStateOf("") }
    var pasteJson by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(OCard).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("🔐 تغيير الرقم السري للوحة المالك", color = OGold, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        OutlinedTextField(value = newPin, onValueChange = { newPin = it }, label = { Text("الرقم السري الجديد (4 أحرف على الأقل)", fontSize = 10.5.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = OGold),
            onClick = {
                if (newPin.trim().length < 4) {
                    Toast.makeText(ctx, "اختر رقماً من 4 خانات على الأقل", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                GameStore.setOwnerPin(ctx, newPin.trim())
                newPin = ""
                Toast.makeText(ctx, "تم تغيير الرقم السري بنجاح ✅", Toast.LENGTH_SHORT).show()
            }
        ) {
            Text("تحديث الرقم السري", color = Color(0xFF0A0D12), fontWeight = FontWeight.ExtraBold)
        }

        HorizontalDivider(color = Color.White.copy(0.12f))
        Text("💾 نسخ احتياطي واستعادة", color = OEmerald, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Button(
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = OEmerald),
            onClick = {
                val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("detective_dz_backup", GameStore.exportBackupJson(ctx)))
                Toast.makeText(ctx, "تم نسخ النسخة الاحتياطية للحافظة ✅", Toast.LENGTH_SHORT).show()
            }
        ) {
            Text("نسخ بيانات اللعبة", color = Color(0xFF04130D), fontWeight = FontWeight.ExtraBold)
        }
        OutlinedTextField(value = pasteJson, onValueChange = { pasteJson = it }, label = { Text("الصق نص النسخة الاحتياطية للاستعادة", fontSize = 10.sp) }, maxLines = 3, modifier = Modifier.fillMaxWidth())
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val ok = GameStore.importBackupJson(ctx, pasteJson)
                if (ok) {
                    pasteJson = ""
                    onChanged()
                    Toast.makeText(ctx, "تمت الاستعادة بنجاح ✅", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(ctx, "صيغة غير صالحة", Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            Text("استعادة النسخة", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun OnlineRoomsLobbyDialog(
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val fbId = remember { GameStore.getFirebaseProjectId(ctx) }
    var roomCode by remember { mutableStateOf(Random.nextInt(100000, 999999).toString()) }
    var pickedRole by remember { mutableStateOf("🕵️ المحقق") }
    val roles = listOf("🕵️ المحقق", "🎭 المجرم", "⚖️ المحامي", "👁 شاهد")

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(OCard)
                .border(1.dp, OCyan.copy(0.6f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("🌐 غرف اللعب الأونلاين (أدوار جماعية)", color = OCyan, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text(
                if (fbId.isBlank()) "الربط السحابي جاهز للتفعيل: أضف Firebase Project ID من لوحة المالك لتشغيل الغرف الحية بين الأجهزة."
                else "مربوط بمشروع Firebase: $fbId",
                color = if (fbId.isBlank()) OGold else OEmerald,
                fontSize = 10.5.sp
            )
            OutlinedTextField(
                value = roomCode,
                onValueChange = { roomCode = it.take(6).filter { c -> c.isDigit() } },
                label = { Text("كود الغرفة (6 أرقام)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("اختر دورك في الغرفة:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                roles.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { r ->
                            val sel = pickedRole == r
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) OCyan.copy(0.25f) else Color.White.copy(0.05f))
                                    .border(0.8.dp, if (sel) OCyan else Color.White.copy(0.14f), RoundedCornerShape(10.dp))
                                    .clickable { pickedRole = r }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(r, color = if (sel) OCyan else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = OCyan),
                    onClick = {
                        val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("room_code", roomCode))
                        Toast.makeText(ctx, "تم نسخ كود الغرفة $roomCode ($pickedRole) ✅", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("نسخ كود الغرفة", color = Color(0xFF04131A), fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp)
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("إغلاق", color = Color.White)
                }
            }
        }
    }
}
