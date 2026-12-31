package com.abdelhak.detective

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private val CBGold = Color(0xFFD9A441)
private val CBRed = Color(0xFFC9303E)
private val CBGreen = Color(0xFF10D98D)
private val CBPaper = Color(0xFFE7DAC0)
private val CBInk = Color(0xFF1E1711)
private val CBDark = Color(0xFF14100D)

@Composable
fun PolaroidSuspectCard(
    suspect: Suspect,
    stamp: SuspectStamp,
    revealCulprit: Boolean,
    portraitRes: Int,
    rotationDeg: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onCycleStamp: () -> Unit
) {
    Box(
        modifier = modifier
            .rotate(rotationDeg)
            .clip(RoundedCornerShape(4.dp))
            .background(CBPaper)
            .border(1.dp, Color(0xFF7D6B52), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(5.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
                Image(
                    painter = painterResource(portraitRes),
                    contentDescription = suspect.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(2.dp))
                )
                // Brass pin on top
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = (-2).dp)
                        .clip(CircleShape)
                        .background(if (revealCulprit && suspect.isCulprit) CBRed else CBGold)
                        .border(1.dp, Color(0xFF2B2012), CircleShape)
                )
                if (stamp != SuspectStamp.NONE) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .rotate(-8f)
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(stamp.color.copy(0.92f))
                            .border(1.dp, Color.White.copy(0.8f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(stamp.label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Text(
                suspect.name.substringBefore(" "),
                color = CBInk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (revealCulprit && suspect.isCulprit) "★ الفاعل" else suspect.role,
                color = if (revealCulprit && suspect.isCulprit) CBRed else Color(0xFF5A4A38),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(onClick = onCycleStamp)
            )
        }
    }
}

@Composable
fun InteractiveRedStringBoard(
    crimeCase: CrimeCase,
    revealCulprit: Boolean,
    portraitProvider: (String) -> Int,
    onOpenCase: () -> Unit,
    onStampChanged: () -> Unit
) {
    val ctx = LocalContext.current
    var stampTick by remember { mutableIntStateOf(0) }
    val suspects = crimeCase.suspects.take(4)

    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        // Red threads drawn behind polaroid cards
        Canvas(modifier = Modifier.fillMaxWidth().height(235.dp)) {
            val w = size.width
            val h = size.height
            val cCenter = Offset(w * 0.5f, h * 0.68f)
            val p1 = Offset(w * 0.16f, h * 0.24f)
            val p2 = Offset(w * 0.50f, h * 0.18f)
            val p3 = Offset(w * 0.84f, h * 0.26f)
            drawLine(CBRed.copy(0.85f), p1, p2, strokeWidth = 3.2f)
            drawLine(CBRed.copy(0.85f), p2, p3, strokeWidth = 3.2f)
            drawLine(CBRed.copy(0.75f), p1, cCenter, strokeWidth = 2.6f)
            drawLine(CBRed.copy(0.75f), p2, cCenter, strokeWidth = 2.8f)
            drawLine(CBRed.copy(0.75f), p3, cCenter, strokeWidth = 2.6f)
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                val rots = listOf(-4f, 2f, 4f)
                suspects.take(3).forEachIndexed { idx, s ->
                    val stamp = remember(stampTick, crimeCase.id, s.id) {
                        GameStore.getSuspectStamp(ctx, crimeCase.id, s.id)
                    }
                    PolaroidSuspectCard(
                        suspect = s,
                        stamp = stamp,
                        revealCulprit = revealCulprit,
                        portraitRes = portraitProvider(s.portraitKey),
                        rotationDeg = rots.getOrElse(idx) { 0f },
                        modifier = Modifier.weight(1f).offset(y = if (idx == 1) 10.dp else 0.dp),
                        onClick = onOpenCase,
                        onCycleStamp = {
                            val next = when (stamp) {
                                SuspectStamp.NONE -> SuspectStamp.PRIMARY
                                SuspectStamp.PRIMARY -> SuspectStamp.WATCH
                                SuspectStamp.WATCH -> SuspectStamp.CLEARED
                                SuspectStamp.CLEARED -> SuspectStamp.NONE
                            }
                            GameStore.setSuspectStamp(ctx, crimeCase.id, s.id, next)
                            stampTick++
                            onStampChanged()
                        }
                    )
                }
            }

            // Central Dossier Card pinned with red stamp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(CBPaper)
                    .border(1.2.dp, Color(0xFF7D6B52), RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCase)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.crime_scene_banner),
                    contentDescription = crimeCase.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(102.dp).height(66.dp).clip(RoundedCornerShape(4.dp)).border(1.dp, CBInk.copy(0.4f), RoundedCornerShape(4.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("الملف السري المميّز", color = Color(0xFF5A4A38), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .rotate(-6f)
                                .border(1.2.dp, CBRed, RoundedCornerShape(3.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("سري للغاية", color = CBRed, fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Text(crimeCase.title, color = CBInk, fontWeight = FontWeight.Black, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${crimeCase.city} · ${crimeCase.clues.size} أدلة · ${crimeCase.suspects.size} مشتبهين", color = Color(0xFF5A4A38), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun ForensicsLabDialog(
    crimeCase: CrimeCase,
    labCost: Int,
    onRunAnalysis: (String, CaseClue) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember { mutableStateOf("بصمات") }
    val modes = listOf("بصمات", "كاميرات", "رسائل محذوفة", "توقيت")
    val report = remember(selectedMode, crimeCase.id) {
        val culprit = crimeCase.suspects.firstOrNull { it.isCulprit } ?: crimeCase.suspects.first()
        when (selectedMode) {
            "بصمات" -> "رُصد تطابق جزئي قرب مسرح الجريمة يرجّح وجود حركة غير اعتيادية من ${culprit.role} (${culprit.name.substringBefore(" ")}) أو شخص يعرف تفاصيل المكان."
            "كاميرات" -> "الفجوة الزمنية المسجلة بين ${crimeCase.timeWindow} تُظهر نشاطاً غير مسجل في الدفتر الرسمي."
            "رسائل محذوفة" -> "استعادة أثر محادثة مشفرة تشير إلى الدافع: ${crimeCase.motive}"
            else -> "مقارنة الإفادة بالزمن تكشف تناقضاً محتملاً في ادعاء «${culprit.alibi}»."
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f).windowInsetsPadding(WindowInsets.systemBars).imePadding()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF14110E))
                .border(1.4.dp, CBGold, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("مختبر الأدلة الجنائية", color = CBGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White) }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { m ->
                    val sel = m == selectedMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) CBGold.copy(0.24f) else Color.White.copy(0.06f))
                            .border(0.9.dp, if (sel) CBGold else Color.White.copy(0.14f), RoundedCornerShape(8.dp))
                            .clickable { selectedMode = m }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(m, color = if (sel) CBGold else Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CBPaper)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("تقرير الفحص المخبري — $selectedMode", color = CBRed, fontWeight = FontWeight.Black, fontSize = 11.5.sp)
                Text(report, color = CBInk, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Button(
                onClick = {
                    val culpritId = crimeCase.suspects.firstOrNull { it.isCulprit }?.id ?: ""
                    val newClue = CaseClue(
                        id = "lab_${System.currentTimeMillis()}",
                        title = "تقرير مختبر: $selectedMode",
                        detail = report,
                        exposesSuspectId = culpritId,
                        isAiGenerated = true
                    )
                    onRunAnalysis(selectedMode, newClue)
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CBGold, contentColor = CBDark),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (labCost > 0) "إضافة التقرير لملف القضية ($labCost)" else "إضافة التقرير لملف القضية (مجاناً)", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun TimelineStripView(crimeCase: CrimeCase) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF17130F))
            .border(0.9.dp, CBGold.copy(0.45f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("شريط التوقيت الزمني (${crimeCase.timeWindow})", color = CBGold, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp)
        crimeCase.suspects.forEach { s ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (s.isFemale) Color(0xFFF472B6) else Color(0xFF38BDF8)))
                Text(s.name.substringBefore(" "), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, modifier = Modifier.width(56.dp))
                Text(s.alibi, color = Color(0xFFD1C5B0), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun NotebookDialog(
    caseId: String,
    suspectName: String,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf(GameStore.loadNotebook(ctx, caseId)) }
    var draft by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f).windowInsetsPadding(WindowInsets.systemBars).imePadding()
                .clip(RoundedCornerShape(16.dp))
                .background(CBPaper)
                .border(1.4.dp, Color(0xFF6B5335), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("مفكرة المحقق", color = CBInk, fontWeight = FontWeight.Black, fontSize = 16.sp)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = CBInk) }
            }
            LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (entries.isEmpty()) {
                    item { Text("لا توجد ملاحظات بعد. سجّل شكوكك أو احفظ أي عبارة مشبوهة أثناء الاستجواب.", color = Color(0xFF6B5A45), fontSize = 11.5.sp) }
                } else {
                    items(entries, key = { it.id }) { e ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (e.isQuote) CBRed.copy(0.12f) else Color.White.copy(0.55f))
                                .padding(8.dp)
                        ) {
                            Text(if (e.isQuote) "مقتبس مشبوه — ${e.suspectName}" else "ملاحظة — ${e.suspectName}", color = if (e.isQuote) CBRed else Color(0xFF5A4A38), fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                            Text(e.text, color = CBInk, fontSize = 12.sp)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("اكتب ملاحظة عن $suspectName...", color = Color(0xFF7D6B52), fontSize = 11.5.sp) },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) {
                        GameStore.addNotebookEntry(ctx, CaseNotebookEntry("n_${System.currentTimeMillis()}", caseId, suspectName, clean, false))
                        entries = GameStore.loadNotebook(ctx, caseId)
                        draft = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = CBInk, contentColor = CBGold)
            ) {
                Text("حفظ في المفكرة", fontWeight = FontWeight.Bold)
            }
        }
    }
}
