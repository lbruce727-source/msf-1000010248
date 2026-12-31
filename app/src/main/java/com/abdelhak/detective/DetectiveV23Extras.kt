package com.abdelhak.detective

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VGold = Color(0xFFF5B942)
private val VCrimson = Color(0xFFFF3B5C)
private val VEmerald = Color(0xFF10D98D)
private val VPaper = Color(0xFFECE2CE)
private val VBg = Color(0xFF120F0B)
private val VCard = Color(0xFF1C1610)
private val VAsh = Color(0xFFB5A996)

@Composable
fun SuspectDossierDialog(
    suspect: Suspect,
    crimeCase: CrimeCase,
    stress: Int,
    stamp: SuspectStamp,
    portraitRes: Int,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .clip(RoundedCornerShape(18.dp))
                .background(VBg)
                .border(1.5.dp, VGold, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("بطاقة هوية المشتبه به", color = VGold, fontWeight = FontWeight.Black, fontSize = 15.5.sp)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = VPaper) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Image(
                        painter = painterResource(portraitRes),
                        contentDescription = suspect.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, VGold.copy(0.8f), RoundedCornerShape(12.dp))
                    )
                    if (stamp != SuspectStamp.NONE) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .offset(y = 6.dp)
                                .rotate(-6f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(stamp.color)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(stamp.label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(suspect.name, color = VPaper, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    Text("${suspect.role} · ${suspect.age} سنة · ${if (suspect.isFemale) "امرأة" else "رجل"}", color = VGold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text("الولاية: ${crimeCase.city}", color = VAsh, fontSize = 11.sp)
                    Text("المحامي: ${suspect.lawyerName}", color = VAsh, fontSize = 11.sp)
                    Text("التوتر الحالي: $stress%", color = if (stress >= 70) VCrimson else VEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VCard)
                    .border(0.8.dp, VGold.copy(0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("الإفادة الرسمية (حجة الغياب):", color = VGold, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                Text(suspect.alibi, color = VPaper, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(4.dp))
                Text("توقيت القضية الحرج:", color = VGold, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                Text(crimeCase.timeWindow, color = VAsh, fontSize = 11.5.sp)
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VGold, contentColor = Color(0xFF14100D)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("إغلاق الملف", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun MugshotsArchiveDialog(
    mugshots: List<MugshotRecord>,
    portraitResolver: (String) -> Int,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.82f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .clip(RoundedCornerShape(18.dp))
                .background(VBg)
                .border(1.5.dp, VGold, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("ألبوم القبض (المجرمون المدانون)", color = VGold, fontWeight = FontWeight.Black, fontSize = 15.5.sp)
                    Text("${mugshots.size} ملفات مغلقة بختم الإدانة", color = VAsh, fontSize = 10.5.sp)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = VPaper) }
            }

            if (mugshots.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("لا توجد صور مدانين بعد.\nاحل أول قضية ليُحفظ الجاني هنا بختم «تم القبض»!", color = VAsh, fontSize = 12.5.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(mugshots) { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VCard)
                                .border(1.dp, VCrimson.copy(0.45f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(66.dp)) {
                                Image(
                                    painter = painterResource(portraitResolver(m.portraitKey)),
                                    contentDescription = m.culpritName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .rotate(-14f)
                                        .border(1.5.dp, VCrimson, RoundedCornerShape(4.dp))
                                        .background(Color.Black.copy(0.55f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text("تم القبض", color = VCrimson, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(m.culpritName, color = VPaper, fontWeight = FontWeight.Black, fontSize = 13.5.sp)
                                Text(m.caseTitle, color = VGold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${m.city} · ${m.role} · ${fmt.format(Date(m.timestampMs))}", color = VAsh, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CrimeSceneHotspotsDialog(
    crimeCase: CrimeCase,
    onClueFound: (CaseClue) -> Unit,
    onDismiss: () -> Unit
) {
    val found = remember { mutableStateListOf<Int>() }
    val culprit = remember(crimeCase) { crimeCase.suspects.firstOrNull { it.isCulprit } ?: crimeCase.suspects.first() }
    val hotspots = remember(crimeCase) {
        listOf(
            Triple(0.22f, 0.42f, CaseClue("hs_1_${crimeCase.id}", "بصمة قرب النافذة", "أثر يد حديث يطابق توقيت ${crimeCase.timeWindow} في ${crimeCase.city}.", culprit.id)),
            Triple(0.54f, 0.62f, CaseClue("hs_2_${crimeCase.id}", "ورقة ممزقة", "قصاصة مخفية تشير مباشرة لدافع: ${crimeCase.motive.take(60)}.", culprit.id)),
            Triple(0.78f, 0.36f, CaseClue("hs_3_${crimeCase.id}", "مفتاح إضافي", "نسخة احتياطية غير مسجلة عند المدخل توحي بتورط ${culprit.role}.", culprit.id))
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .clip(RoundedCornerShape(18.dp))
                .background(VBg)
                .border(1.5.dp, VGold, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("تفتيش مسرح الجريمة", color = VGold, fontWeight = FontWeight.Black, fontSize = 15.5.sp)
                    Text("اضغط على النقاط المضيئة (${found.size}/3 أدلة مكتشفة)", color = VAsh, fontSize = 10.5.sp)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = VPaper) }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.2.dp, VGold.copy(0.6f), RoundedCornerShape(12.dp))
            ) {
                val maxW = maxWidth
                val maxH = maxHeight
                Image(
                    painter = painterResource(R.drawable.crime_scene_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                hotspots.forEachIndexed { idx, (fx, fy, clue) ->
                    val isFound = idx in found
                    Box(
                        modifier = Modifier
                            .offset(x = maxW * fx - 20.dp, y = maxH * fy - 20.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isFound) VEmerald.copy(0.35f) else VGold.copy(0.30f))
                            .border(2.dp, if (isFound) VEmerald else VGold, CircleShape)
                            .clickable(enabled = !isFound) {
                                found.add(idx)
                                onClueFound(clue)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (isFound) "✓" else "?", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    }
                }
            }

            if (found.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    found.forEach { idx ->
                        val c = hotspots[idx].third
                        Text("• ${c.title}: ${c.detail}", color = VEmerald, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
            } else {
                Text("ابحث في أرجاء الصورة واضغط على الدوائر الذهبية لجمع أدلة إضافية قبل مواجهة المشتبه به.", color = VAsh, fontSize = 11.5.sp)
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VGold, contentColor = Color(0xFF14100D)),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (found.size == 3) "ممتاز! إغلاق والعودة للاستجواب" else "العودة للاستجواب", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun SecretInformantDialog(
    crimeCase: CrimeCase,
    activeSuspect: Suspect,
    dialect: DialectMode,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var tip by remember { mutableStateOf("") }

    LaunchedEffect(crimeCase.id) {
        loading = true
        tip = GeminiDetectiveEngine.askSecretInformant(GameStore.getGeminiKey(ctx), dialect, crimeCase, activeSuspect)
        loading = false
    }

    val pulse = rememberInfiniteTransition(label = "infPulse")
    val sc by pulse.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sc")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0C120E))
                .border(1.5.dp, VEmerald, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(10.dp).scale(sc).clip(CircleShape).background(VEmerald))
                    Text("اتصال مشفر · مخبر سري", color = VEmerald, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = VPaper) }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF132018))
                    .border(1.dp, VEmerald.copy(0.4f), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                if (loading) {
                    Text("جاري تشفير الخط واستلام المعلومة...", color = VAsh, fontSize = 12.sp)
                } else {
                    Text("«$tip»", color = VPaper, fontSize = 13.sp, lineHeight = 20.sp)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        loading = true
                        scope.launch {
                            tip = GeminiDetectiveEngine.askSecretInformant(GameStore.getGeminiKey(ctx), dialect, crimeCase, activeSuspect)
                            loading = false
                        }
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("معلومة أخرى", color = VEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VEmerald, contentColor = Color(0xFF041A12)),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("فهمت، أغلق الخط", fontWeight = FontWeight.Black, fontSize = 12.sp) }
            }
        }
    }
}
