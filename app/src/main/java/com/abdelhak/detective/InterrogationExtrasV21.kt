package com.abdelhak.detective

import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RGold = Color(0xFFD9A441)
private val RRed = Color(0xFFC9303E)
private val RCrimson = Color(0xFFFF3B5C)
private val RGreen = Color(0xFF10D98D)
private val RPaper = Color(0xFFE7DAC0)
private val RInk = Color(0xFF1E1711)
private val RDark = Color(0xFF130F0B)

@Composable
fun BrassPolygraphMeter(
    stress: Int,
    emotionLabel: String,
    modifier: Modifier = Modifier
) {
    val animStress by animateFloatAsState(
        targetValue = stress.coerceIn(0, 100).toFloat(),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "needle"
    )
    val gaugeColor = when {
        stress >= 75 -> RRed
        stress >= 45 -> RGold
        else -> RGreen
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1C1610).copy(0.95f))
            .border(1.4.dp, RGold, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.width(154.dp).height(58.dp), contentAlignment = Alignment.BottomCenter) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 11f, cap = StrokeCap.Round)
                val arcSize = Size(size.width - 20f, (size.height - 8f) * 2f)
                val tl = Offset(10f, 8f)
                drawArc(RGreen, 180f, 60f, false, tl, arcSize, style = stroke)
                drawArc(RGold, 240f, 60f, false, tl, arcSize, style = stroke)
                drawArc(RRed, 300f, 60f, false, tl, arcSize, style = stroke)

                val angleDeg = 180.0 + (animStress / 100.0) * 180.0
                val rad = angleDeg * PI / 180.0
                val pivot = Offset(size.width / 2f, size.height - 4f)
                val radius = size.height - 14f
                val tip = Offset(
                    pivot.x + (radius * cos(rad)).toFloat(),
                    pivot.y + (radius * sin(rad)).toFloat()
                )
                drawLine(Color(0xFFFFF3D1), pivot, tip, strokeWidth = 5f, cap = StrokeCap.Round)
                drawCircle(RGold, radius = 8f, center = pivot)
            }
        }
        Text(
            "مؤشر التوتر: $stress% · $emotionLabel",
            color = gaugeColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
fun CctvFootageDialog(
    crimeCase: CrimeCase,
    suspect: Suspect,
    onConfront: (String, CaseClue) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var selectedCam by remember { mutableStateOf("CAM-04") }
    var playing by remember { mutableStateOf(true) }
    var speed2x by remember { mutableStateOf(false) }
    var zoomIn by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0.0f) }
    var frames by remember {
        val base = crimeCase.timeWindow.take(5).ifBlank { "19:00" }
        mutableStateOf(
            listOf(
                CctvFrameEvent("$base:04", "CAM-01", "رصد دخول شخص يطابق بنية ${suspect.name} عبر المدخل الرئيسي.", 0.16f, 0.58f, false),
                CctvFrameEvent("$base:13", "CAM-02", "التفات سريع نحو الكاميرا قبل التوجه لموقع الحادثة.", 0.41f, 0.54f, false),
                CctvFrameEvent("$base:22", "CAM-04", "توقّف مريب قرب النقطة الحساسة رغم إنكار ${suspect.name}!", 0.67f, 0.52f, true),
                CctvFrameEvent("$base:31", "CAM-02", "مغادرة مسرعة عبر الممر الخلفي مع إخفاء غرض تحت المعطف.", 0.85f, 0.56f, true)
            )
        )
    }
    var aiLoading by remember { mutableStateOf(true) }

    LaunchedEffect(crimeCase.id, suspect.id) {
        aiLoading = true
        frames = GeminiDetectiveEngine.generateCctvTimeline(GameStore.getGeminiKey(ctx), crimeCase, suspect)
        aiLoading = false
    }

    LaunchedEffect(playing, speed2x) {
        while (playing) {
            delay(if (speed2x) 85 else 170)
            progress += if (speed2x) 0.022f else 0.012f
            if (progress >= 1f) progress = 0f
        }
    }

    val frameIdx = (progress * frames.size).toInt().coerceIn(0, (frames.size - 1).coerceAtLeast(0))
    val activeFrame = frames.getOrNull(frameIdx) ?: frames.first()
    val camBgRes = when (selectedCam) {
        "CAM-01" -> R.drawable.crime_scene_banner
        "CAM-02" -> R.drawable.interrogation_room_a
        else -> R.drawable.cctv_frame
    }
    val tintColor = when (selectedCam) {
        "CAM-01" -> Color(0xFF0E2918).copy(0.32f)
        "CAM-02" -> Color(0xFF2B200E).copy(0.28f)
        else -> Color(0xFF091314).copy(0.25f)
    }

    val inf = rememberInfiniteTransition(label = "cctv")
    val recAlpha by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "rec"
    )
    val panX = (progress - 0.5f) * (if (zoomIn) -90f else -28f)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0A0D0E))
                .border(1.5.dp, RGold, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("مراقبة الفيديو المتحركة — $selectedCam", color = RGold, fontWeight = FontWeight.Black, fontSize = 13.5.sp)
                    Text(if (aiLoading) "جاري مطابقة التسجيل مع القضية..." else "متطابق مع: ${crimeCase.title}", color = Color(0xFF9BE7B8), fontSize = 10.sp, maxLines = 1)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White) }
            }

            // Camera Switcher Tabs
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("CAM-01" to "المدخل", "CAM-02" to "الممر", "CAM-04" to "الخزنة").forEach { (code, label) ->
                    val sel = selectedCam == code
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) RGold.copy(0.24f) else Color(0xFF171D1B))
                            .border(0.8.dp, if (sel) RGold else Color(0xFF33403A), RoundedCornerShape(8.dp))
                            .clickable { selectedCam = code }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$code · $label", color = if (sel) RGold else RPaper, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Animated Multi-Camera Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.2.dp, if (activeFrame.suspicious) RCrimson else Color(0xFF3E4A42), RoundedCornerShape(10.dp))
            ) {
                Image(
                    painter = painterResource(camBgRes),
                    contentDescription = "CCTV",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = if (zoomIn) 1.45f else 1.12f
                            scaleY = if (zoomIn) 1.45f else 1.12f
                            translationX = panX
                        }
                        .alpha(0.92f)
                )
                Box(modifier = Modifier.fillMaxSize().background(tintColor))

                // Moving Silhouette + Motion Tracking Box + Scanlines
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Scanlines
                    var y = 0f
                    while (y < h) {
                        drawLine(Color.Black.copy(0.25f), Offset(0f, y), Offset(w, y), strokeWidth = 1.4f)
                        y += 5f
                    }
                    // Walking suspect silhouette
                    val sx = w * (0.12f + progress * 0.76f)
                    val bob = kotlin.math.sin(progress * 42f).toFloat() * 4f
                    val sy = h * 0.56f + bob
                    val bodyCol = Color(0xFF0A0D0C).copy(0.84f)
                    // Head + torso + stride legs
                    drawCircle(bodyCol, radius = 11f, center = Offset(sx, sy - 34f))
                    drawRoundRect(
                        color = bodyCol,
                        topLeft = Offset(sx - 12f, sy - 22f),
                        size = androidx.compose.ui.geometry.Size(24f, 42f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                    )
                    val stride = kotlin.math.sin(progress * 36f).toFloat() * 10f
                    drawLine(bodyCol, Offset(sx - 5f, sy + 18f), Offset(sx - 5f - stride, sy + 46f), strokeWidth = 6f, cap = StrokeCap.Round)
                    drawLine(bodyCol, Offset(sx + 5f, sy + 18f), Offset(sx + 5f + stride, sy + 46f), strokeWidth = 6f, cap = StrokeCap.Round)

                    // Tracking box around moving suspect
                    val boxCol = if (activeFrame.suspicious) Color(0xFFFF3B5C) else Color(0xFF10D98D)
                    val bx = sx - 24f
                    val by = sy - 50f
                    val bw = 48f
                    val bh = 102f
                    val cLen = 10f
                    drawLine(boxCol, Offset(bx, by), Offset(bx + cLen, by), 2.5f)
                    drawLine(boxCol, Offset(bx, by), Offset(bx, by + cLen), 2.5f)
                    drawLine(boxCol, Offset(bx + bw, by), Offset(bx + bw - cLen, by), 2.5f)
                    drawLine(boxCol, Offset(bx + bw, by), Offset(bx + bw, by + cLen), 2.5f)
                    drawLine(boxCol, Offset(bx, by + bh), Offset(bx + cLen, by + bh), 2.5f)
                    drawLine(boxCol, Offset(bx, by + bh), Offset(bx, by + bh - cLen), 2.5f)
                    drawLine(boxCol, Offset(bx + bw, by + bh), Offset(bx + bw - cLen, by + bh), 2.5f)
                    drawLine(boxCol, Offset(bx + bw, by + bh), Offset(bx + bw, by + bh - cLen), 2.5f)
                }

                // Top REC + Motion Alert
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(9.dp).alpha(if (playing) recAlpha else 0.4f).clip(CircleShape).background(Color(0xFFFF2B2B)))
                    Text(if (playing) "REC" else "PAUSE", color = Color.White, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, fontSize = 10.5.sp)
                    if (activeFrame.suspicious) {
                        Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(RCrimson).padding(horizontal = 5.dp, vertical = 1.dp)) {
                            Text("حركة مشبوهة", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text(
                    "$selectedCam · ${crimeCase.city} · ${activeFrame.timeLabel}",
                    color = Color(0xFFB5F5CE),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.5.sp,
                    modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(0.65f)).padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Timeline scrubber
            Slider(
                value = progress,
                onValueChange = { progress = it },
                colors = SliderDefaults.colors(thumbColor = RGold, activeTrackColor = if (activeFrame.suspicious) RCrimson else RGold),
                modifier = Modifier.fillMaxWidth().height(26.dp)
            )

            // Playback controls
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { playing = !playing },
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) { Text(if (playing) "إيقاف" else "تشغيل", color = RGold, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { speed2x = !speed2x },
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) { Text(if (speed2x) "السرعة 2x" else "السرعة 1x", color = RPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { zoomIn = !zoomIn },
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) { Text(if (zoomIn) "إبعاد" else "تكبير", color = if (zoomIn) Color(0xFF10D98D) else RPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }

            // Current frame description
            Text(
                "[${activeFrame.timeLabel}] ${activeFrame.caption}",
                color = if (activeFrame.suspicious) Color(0xFFFFB4B4) else RPaper,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF141819))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )

            Button(
                onClick = {
                    playing = false
                    val q = "جمّدت لك لقطة $selectedCam عند الساعة ${activeFrame.timeLabel}! ${activeFrame.caption} كيف تفسّر وجودك هناك في قضية «${crimeCase.title}»؟"
                    val clue = CaseClue(
                        id = "cctv_${selectedCam}_${System.currentTimeMillis()}",
                        title = "لقطة $selectedCam (${activeFrame.timeLabel})",
                        detail = activeFrame.caption,
                        exposesSuspectId = suspect.id
                    )
                    onConfront(q, clue)
                },
                colors = ButtonDefaults.buttonColors(containerColor = RCrimson, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("جمّد اللقطة وواجه ${suspect.name}!", fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun CriticalMinuteDialog(
    crimeCase: CrimeCase,
    suspect: Suspect,
    onResult: (Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = remember(crimeCase.id, suspect.id) {
        listOf(
            Triple("توقيت انقطاع الكهرباء / الدخول غير المسجل (${crimeCase.timeWindow})", true, "أصبت الثغرة القاتلة! توتره قفز +30%!"),
            Triple("لون ملابس الشاهد في الصباح الباكر", false, "ليست هذه الثغرة الزمنية الأهم، حاول التركيز على وقت الحادثة."),
            Triple("مكان ركن السيارة خارج الحي قبل يومين", false, "تفصيل بعيد عن الدقيقة الحاسمة للجريمة.")
        )
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(RDark)
                .border(1.4.dp, RGold, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("إعادة تمثيل الدقيقة الحاسمة", color = RGold, fontWeight = FontWeight.Black, fontSize = 15.5.sp)
            Text("اختر الثغرة القاتلة لكسر حجة ${suspect.name} ورفع توتره +30% فوراً:", color = RPaper, fontSize = 11.5.sp)
            options.forEach { (label, correct, msg) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(RPaper)
                        .clickable { onResult(correct, msg) }
                        .padding(12.dp)
                ) {
                    Text(label, color = RInk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun CrossInterrogationDialog(
    crimeCase: CrimeCase,
    activeSuspect: Suspect,
    onSelectSecond: (Suspect) -> Unit,
    onDismiss: () -> Unit
) {
    val others = crimeCase.suspects.filterNot { it.id == activeSuspect.id }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(RDark)
                .border(1.4.dp, RGold, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("مواجهة مشتبهين اثنين معاً", color = RGold, fontWeight = FontWeight.Black, fontSize = 15.5.sp)
            Text("اختر شخصاً لمواجهة ${activeSuspect.name} وجهاً لوجه وكشف التناقض:", color = RPaper, fontSize = 11.sp)
            others.forEach { s ->
                Button(
                    onClick = { onSelectSecond(s) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF231C14), contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("${s.name} (${s.role})", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TapeRecordDialog(
    tapes: List<TapeRecord>,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf<TapeRecord?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f).windowInsetsPadding(WindowInsets.systemBars).imePadding()
                .fillMaxHeight(0.8f)
                .clip(RoundedCornerShape(16.dp))
                .background(RDark)
                .border(1.4.dp, RGold, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("أرشيف أشرطة التسجيل (REC · TAPE)", color = RGold, fontWeight = FontWeight.Black, fontSize = 14.5.sp)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "إغلاق", tint = Color.White) }
            }
            if (selected != null) {
                TextButton(onClick = { selected = null }) { Text("← رجوع إلى قائمة الأشرطة", color = RGold) }
                Text("${selected!!.caseTitle} — ${selected!!.suspectName}", color = RPaper, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                LazyColumn(modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(RPaper).padding(10.dp)) {
                    item { Text(selected!!.transcript, color = RInk, fontSize = 12.sp, lineHeight = 18.sp) }
                }
            } else if (tapes.isEmpty()) {
                Text("لا توجد تسجيلات محفوظة بعد. كل استجواب يُحفظ تلقائياً عند الخروج أو إغلاق القضية.", color = Color(0xFFB8A994), fontSize = 12.sp, textAlign = TextAlign.Center)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tapes, key = { it.id }) { t ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1F1913))
                                .border(0.9.dp, RGold.copy(0.4f), RoundedCornerShape(10.dp))
                                .clickable { selected = t }
                                .padding(12.dp)
                        ) {
                            Text("REC · ${t.caseTitle}", color = RGold, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Text("المشتبه به: ${t.suspectName}", color = RPaper, fontSize = 10.5.sp)
                        }
                    }
                }
            }
        }
    }
}
